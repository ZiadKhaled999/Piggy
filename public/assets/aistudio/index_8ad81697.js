import crypto from 'crypto';
import express from 'express';
import { neon } from '@neondatabase/serverless';
import { ClerkExpressWithAuth, clerkClient } from '@clerk/clerk-sdk-node';
import { getVercelOidcToken } from '@vercel/oidc';
import { ExternalAccountClient } from 'google-auth-library';

const app = express();
app.use(express.json({ limit: '5mb' }));

const sql = neon(process.env.DATABASE_URL);

// ==========================================
// CORS FOR ADMIN DASHBOARD (CLOUDFLARE PAGES)
// ==========================================
const allowedOrigins = (process.env.ADMIN_CORS_ORIGIN || '')
  .split(',')
  .map((o) => o.trim())
  .filter(Boolean);

app.use((req, res, next) => {
  const origin = req.headers.origin;
  if (origin && (allowedOrigins.length === 0 || allowedOrigins.includes(origin))) {
    res.setHeader('Access-Control-Allow-Origin', origin);
    res.setHeader('Vary', 'Origin');
  }
  res.setHeader('Access-Control-Allow-Methods', 'GET,POST,PATCH,DELETE,OPTIONS');
  res.setHeader('Access-Control-Allow-Headers', 'Authorization,Content-Type');

  if (req.method === 'OPTIONS') {
    return res.status(204).end();
  }
  next();
});

app.use(ClerkExpressWithAuth());

// Every user-owned table. Order = parent before child.
const TABLES = {
  onboarding_answers:   { pk: 'id',     sync: true,  order: 1,  anonymous: true  },
  user_preferences:     { pk: 'userId', sync: true,  order: 2,  anonymous: false },
  streak_dates:         { pk: 'id',     sync: true,  order: 3,  anonymous: false },
  goals:                { pk: 'id',     sync: true,  order: 4,  anonymous: false },
  accounts:             { pk: 'id',     sync: true,  order: 5,  anonymous: false },
  loans:                { pk: 'id',     sync: true,  order: 6,  anonymous: false },
  assets:               { pk: 'id',     sync: true,  order: 7,  anonymous: false },
  subscriptions:        { pk: 'id',     sync: true,  order: 8,  anonymous: false },
  journal_entries:      { pk: 'id',     sync: true,  order: 9,  anonymous: false },
  postings:             { pk: 'id',     sync: true,  order: 10, anonymous: false },
  transactions:         { pk: 'id',     sync: true,  order: 11, anonymous: false },
  loan_payments:        { pk: 'id',     sync: true,  order: 12, anonymous: false },
  account_transactions: { pk: 'id',     sync: true,  order: 13, anonymous: false },
  pending_transactions: { pk: 'id',     sync: true,  order: 14, anonymous: false },
  ai_conversations:     { pk: 'id',     sync: true,  order: 15, anonymous: false },
  ai_chat_messages:     { pk: 'id',     sync: true,  order: 16, anonymous: false },

  // Global — never synced per user
  live_market_rates:    { sync: false },
  portfolio_history:    { sync: false }
};

const MAX_BATCH = 500;
const DEFAULT_ADMINS = ['albhyrytwamrwhy@gmail.com', 'weroperking@gmail.com'];

function getAllowedAdminEmails() {
  const raw = process.env.ADMIN_ALLOWED_EMAILS || process.env.ADMIN_ALLOWED_EMAIL || '';
  const list = raw
    .split(',')
    .map((e) => e.trim().toLowerCase())
    .filter(Boolean);
  return list.length > 0 ? list : DEFAULT_ADMINS;
}

async function resolveVerifiedEmail(req) {
  const claimsEmail =
    req.auth?.sessionClaims?.email ||
    req.auth?.sessionClaims?.primary_email_address ||
    req.auth?.sessionClaims?.email_address;

  if (typeof claimsEmail === 'string' && claimsEmail.trim()) {
    return claimsEmail.trim().toLowerCase();
  }

  const userId = req.auth?.userId;
  if (!userId) return null;

  const user = await clerkClient.users.getUser(userId);
  const primary = user.emailAddresses?.find((e) => e.id === user.primaryEmailAddressId);
  const verified = primary?.verification?.status === 'verified'
    ? primary.emailAddress
    : user.emailAddresses?.find((e) => e.verification?.status === 'verified')?.emailAddress;

  return verified ? verified.trim().toLowerCase() : null;
}

function requireUser(req, res, next) {
  if (!req.auth?.userId) {
    return res.status(401).json({ error: 'Unauthorized' });
  }
  next();
}

async function requireAdmin(req, res, next) {
  if (!req.auth?.userId) {
    return res.status(401).json({ error: 'Unauthorized' });
  }
  try {
    const email = await resolveVerifiedEmail(req);
    const allowed = getAllowedAdminEmails();
    if (!email || !allowed.includes(email)) {
      return res.status(403).json({ error: 'Forbidden: Admin access denied' });
    }
    req.adminEmail = email;
    next();
  } catch (err) {
    console.error('Admin auth error:', err);
    res.status(401).json({ error: 'Unauthorized' });
  }
}

// ==========================================
// KEYLESS VERCEL OIDC -> FCM HTTP V1 SENDER
// ==========================================
let fcmAuthClient = null;
let fcmAuthCacheKey = null;

const WIF_AUDIENCE_RE =
  /^\/\/iam\.googleapis\.com\/projects\/\d+\/locations\/[^/]+\/workloadIdentityPools\/[^/]+\/providers\/[^/]+$/;

function cleanEnv(value) {
  if (typeof value !== 'string') return '';
  return value.trim().replace(/^['"]|['"]$/g, '').trim();
}

function normalizeWifAudience(raw) {
  let value = cleanEnv(raw).replace(/\/+$/, '');
  if (!value) return '';

  if (value.startsWith('https://iam.googleapis.com/')) {
    value = `//iam.googleapis.com/${value.slice('https://iam.googleapis.com/'.length)}`;
  } else if (value.startsWith('http://iam.googleapis.com/')) {
    value = `//iam.googleapis.com/${value.slice('http://iam.googleapis.com/'.length)}`;
  } else if (value.startsWith('iam.googleapis.com/')) {
    value = `//${value}`;
  } else if (value.startsWith('projects/')) {
    value = `//iam.googleapis.com/${value}`;
  }

  return value;
}

function resolveFcmConfig() {
  const gcpProjectIdEnv = cleanEnv(process.env.GCP_PROJECT_ID);
  const projectId =
    cleanEnv(process.env.FIREBASE_PROJECT_ID) ||
    (gcpProjectIdEnv && !/^\d+$/.test(gcpProjectIdEnv) ? gcpProjectIdEnv : '') ||
    'piggy-ledger99';

  const serviceAccountEmail =
    cleanEnv(process.env.GCP_SERVICE_ACCOUNT_EMAIL) ||
    cleanEnv(process.env.GCP_SERVICE_ACCOUNT);

  const rawAudience =
    cleanEnv(process.env.GCP_AUDIENCE) ||
    cleanEnv(process.env.GOOGLE_EXTERNAL_ACCOUNT_AUDIENCE) ||
    cleanEnv(process.env.GCP_WORKLOAD_IDENTITY_POOL_PROVIDER);

  const projectNumber =
    cleanEnv(process.env.GCP_PROJECT_NUMBER) || gcpProjectIdEnv;
  const location =
    cleanEnv(process.env.GCP_WORKLOAD_IDENTITY_POOL_LOCATION) || 'global';
  const poolId =
    cleanEnv(process.env.GCP_WORKLOAD_IDENTITY_POOL_ID) ||
    cleanEnv(process.env.GCP_POOL_ID);
  const providerId =
    cleanEnv(process.env.GCP_WORKLOAD_IDENTITY_PROVIDER_ID) ||
    cleanEnv(process.env.GCP_WORKLOAD_IDENTITY_POOL_PROVIDER_ID) ||
    cleanEnv(process.env.GCP_PROVIDER_ID);

  let audience = '';

  if (rawAudience) {
    audience = normalizeWifAudience(rawAudience);
  } else if (
    providerId &&
    (providerId.includes('projects/') || providerId.includes('iam.googleapis.com/'))
  ) {
    audience = normalizeWifAudience(providerId);
  } else {
    const missing = [];
    if (!projectNumber) missing.push('GCP_PROJECT_NUMBER / GCP_PROJECT_ID');
    if (!poolId) missing.push('GCP_WORKLOAD_IDENTITY_POOL_ID / GCP_POOL_ID');
    if (!providerId) missing.push('GCP_WORKLOAD_IDENTITY_PROVIDER_ID / GCP_PROVIDER_ID');
    if (missing.length > 0) {
      throw new Error(
        `Missing FCM Workload Identity env var(s): ${missing.join(', ')}.`
      );
    }
    if (!/^\d+$/.test(projectNumber)) {
      throw new Error(
        `GCP_PROJECT_NUMBER / GCP_PROJECT_ID must be your numeric Google Cloud Project Number (digits only), got "${projectNumber}". Add GCP_PROJECT_NUMBER in Vercel or update GCP_PROJECT_ID to the numeric project number.`
      );
    }
    audience = `//iam.googleapis.com/projects/${projectNumber}/locations/${location}/workloadIdentityPools/${poolId}/providers/${providerId}`;
  }

  if (!WIF_AUDIENCE_RE.test(audience)) {
    throw new Error(
      `Invalid GCP Workload Identity audience "${audience}". Expected format: //iam.googleapis.com/projects/<PROJECT_NUMBER>/locations/global/workloadIdentityPools/<POOL_ID>/providers/<PROVIDER_ID>`
    );
  }

  if (!serviceAccountEmail || !serviceAccountEmail.includes('@')) {
    throw new Error(
      'Missing or invalid GCP_SERVICE_ACCOUNT / GCP_SERVICE_ACCOUNT_EMAIL in Vercel environment variables.'
    );
  }

  return { projectId, audience, serviceAccountEmail };
}

function getFcmAuthClient() {
  const { projectId, audience, serviceAccountEmail } = resolveFcmConfig();
  const cacheKey = `${projectId}|${audience}|${serviceAccountEmail}`;

  if (fcmAuthClient && fcmAuthCacheKey === cacheKey) {
    return { client: fcmAuthClient, audience, projectId };
  }

  const client = ExternalAccountClient.fromJSON({
    type: 'external_account',
    audience,
    subject_token_type: 'urn:ietf:params:oauth:token-type:jwt',
    token_url: 'https://sts.googleapis.com/v1/token',
    service_account_impersonation_url: `https://iamcredentials.googleapis.com/v1/projects/-/serviceAccounts/${serviceAccountEmail}:generateAccessToken`,
    scopes: ['https://www.googleapis.com/auth/firebase.messaging'],
    subject_token_supplier: {
      getSubjectToken: async () => {
        const oidcToken = await getVercelOidcToken({ audience });
        if (!oidcToken) {
          throw new Error(
            'Vercel OIDC token was empty. Verify OIDC Federation is enabled in Vercel Project Settings.'
          );
        }
        return oidcToken;
      }
    }
  });

  fcmAuthClient = client;
  fcmAuthCacheKey = cacheKey;
  return { client, audience, projectId };
}

async function getFcmAccessToken() {
  const { client, audience, projectId } = getFcmAuthClient();
  try {
    const result = await client.getAccessToken();
    const accessToken = typeof result === 'string' ? result : result?.token;
    if (!accessToken) {
      throw new Error('Google STS returned an empty access token.');
    }
    return { accessToken, projectId };
  } catch (err) {
    fcmAuthClient = null;
    fcmAuthCacheKey = null;
    const msg = err?.message || String(err);
    if (msg.includes('invalid_target')) {
      throw new Error(
        `${msg} (resolved audience: "${audience}". Verify this exact pool and provider exist and are Enabled in Google Cloud IAM -> Workload Identity Federation, and that the project number is numeric.)`
      );
    }
    throw err;
  }
}

async function sendFcmDataMessage(token, dataPayload, accessToken, projectId) {
  const stringData = Object.fromEntries(
    Object.entries(dataPayload)
      .filter(([, v]) => v !== undefined && v !== null)
      .map(([k, v]) => [String(k), String(v)])
  );

  const response = await fetch(
    `https://fcm.googleapis.com/v1/projects/${projectId}/messages:send`,
    {
      method: 'POST',
      headers: {
        Authorization: `Bearer ${accessToken}`,
        'Content-Type': 'application/json'
      },
      body: JSON.stringify({
        message: {
          token,
          data: stringData,
          android: {
            priority: dataPayload.type === 'silent_sync' ? 'normal' : 'high'
          }
        }
      })
    }
  );

  if (response.ok) {
    return { ok: true, deadToken: false };
  }

  const errBody = await response.json().catch(() => ({}));
  const fcmErrorCode =
    errBody?.error?.details?.find((d) => d?.errorCode)?.errorCode ||
    errBody?.error?.status ||
    '';

  const deadToken =
    fcmErrorCode === 'UNREGISTERED' ||
    (response.status === 404 && JSON.stringify(errBody).includes('UNREGISTERED'));

  return { ok: false, deadToken, error: errBody?.error?.message || `FCM ${response.status}` };
}

async function dispatchToTokens(tokens, dataPayload) {
  if (!Array.isArray(tokens) || tokens.length === 0) {
    return { sentCount: 0, failedCount: 0 };
  }

  const { accessToken, projectId } = await getFcmAccessToken();

  let sentCount = 0;
  let failedCount = 0;
  const deadTokens = [];

  for (const row of tokens) {
    const res = await sendFcmDataMessage(row.fcm_token, dataPayload, accessToken, projectId);
    if (res.ok) {
      sentCount += 1;
    } else {
      failedCount += 1;
      if (res.deadToken) {
        deadTokens.push(row.fcm_token);
      }
    }
  }

  if (deadTokens.length > 0) {
    await sql(
      `UPDATE device_tokens
       SET is_active = false, "updatedAt" = $1
       WHERE fcm_token = ANY($2::text[])`,
      [Date.now(), deadTokens]
    );
  }

  return { sentCount, failedCount };
}

async function triggerSilentSyncForUser(userId, excludeToken = null) {
  if (!userId) return;
  const rows = excludeToken
    ? await sql(
        `SELECT fcm_token FROM device_tokens
         WHERE "userId" = $1 AND is_active = true AND fcm_token <> $2`,
        [userId, excludeToken]
      )
    : await sql(
        `SELECT fcm_token FROM device_tokens
         WHERE "userId" = $1 AND is_active = true`,
        [userId]
      );

  if (rows.length === 0) return;

  await dispatchToTokens(rows, {
    campaignId: `sync_${crypto.randomUUID()}`,
    title: '',
    body: '',
    type: 'silent_sync',
    deep_link: '',
    sentAt: String(Date.now())
  });
}

app.get('/health', (req, res) => res.send('OK'));

// ==========================================
// BLOCK LEGACY ENDPOINTS (Old App Killswitch)
// ==========================================
app.all('/sync/push/:table', (req, res) => res.status(410).json({ error: 'Legacy sync endpoint deprecated. Please update the app.' }));
app.all('/sync/pull/:table', (req, res) => res.status(410).json({ error: 'Legacy sync endpoint deprecated. Please update the app.' }));
app.all('/sync/delete/:table/:id', (req, res) => res.status(410).json({ error: 'Legacy sync endpoint deprecated. Please update the app.' }));

// ==========================================
// NEW BATCH ENDPOINTS
// ==========================================

// ================= PUSH =================
app.post('/sync/push', async (req, res) => {
  const userId = req.auth?.userId;
  if (!userId) return res.status(401).json({ error: 'Unauthorized' });

  const { changes, source_fcm_token } = req.body || {};
  if (!Array.isArray(changes) || changes.length === 0) {
    return res.status(400).json({ error: 'Missing changes[]' });
  }
  if (changes.length > MAX_BATCH) {
    return res.status(413).json({ error: `Max ${MAX_BATCH} changes per batch` });
  }

  const accepted = [];
  const conflicts = [];
  const skipped = [];
  const syncRows = [];

  const sorted = [...changes].sort(
    (a, b) => (TABLES[a.table]?.order ?? 99) - (TABLES[b.table]?.order ?? 99)
  );

  try {
    for (const change of sorted) {
      const table = change.table;
      const cfg = TABLES[table];

      if (!cfg || !cfg.sync) {
        skipped.push({ table, id: change?.data?.['id'] || null, reason: 'not_syncable' });
        continue;
      }

      const data = change.data;
      if (!data || typeof data !== 'object') {
        skipped.push({ table, id: null, reason: 'no_data' });
        continue;
      }

      const pk = cfg.pk;
      const row = { ...data };

      // Server owns userId. Only anonymous onboarding may keep null.
      const isAnonymous = cfg.anonymous && row.userId == null;
      if (!isAnonymous) row.userId = userId;

      row.isSynced = true;
      if (row.updatedAt == null) row.updatedAt = Date.now();
      if (row.is_deleted == null) row.is_deleted = false;

      const pkValue = row[pk];
      if (!pkValue) {
        skipped.push({ table, id: null, reason: 'no_pk' });
        continue;
      }

      const columns = Object.keys(row);
      const quoted = columns.map(c => `"${c}"`).join(', ');
      const placeholders = columns.map((_, i) => `$${i + 1}`).join(', ');
      const updateSet = columns
        .filter(c => c !== pk)
        .map(c => `"${c}" = EXCLUDED."${c}"`)
        .join(', ');
      const values = columns.map(c => row[c]);

      const query = `
        INSERT INTO "${table}" (${quoted})
        VALUES (${placeholders})
        ON CONFLICT ("${pk}") DO UPDATE SET ${updateSet}
        WHERE "${table}"."updatedAt" <= EXCLUDED."updatedAt"
          AND "${table}"."userId" IS NOT DISTINCT FROM EXCLUDED."userId"
        RETURNING *;
      `;

      let result;
      try {
        result = await sql(query, values);
      } catch (e) {
        console.error(`push ${table}/${pkValue}`, e.message);
        skipped.push({ table, id: String(pkValue), reason: e.message });
        continue;
      }

      if (Array.isArray(result) && result.length > 0) {
        const saved = result[0];
        accepted.push({ table, id: saved[pk] });

        if (saved.userId != null) {
          syncRows.push([
            saved.userId,
            table,
            String(saved[pk]),
            Number(saved.updatedAt) || Date.now(),
            !!saved.is_deleted,
            JSON.stringify(saved)
          ]);
        }
      } else {
        // Server rejected: newer row exists, or row belongs to another user
        const existing = await sql(
          `SELECT * FROM "${table}" WHERE "${pk}" = $1`,
          [pkValue]
        );

        if (existing.length > 0) {
          const e = existing[0];
          const sameOwner = cfg.anonymous
            ? (e.userId == null || e.userId === userId)
            : e.userId === userId;

          if (sameOwner) {
            conflicts.push({ table, data: e });
          } else {
            skipped.push({ table, id: String(pkValue), reason: 'foreign_row' });
          }
        } else {
          skipped.push({ table, id: String(pkValue), reason: 'not_found' });
        }
      }
    }

    if (syncRows.length > 0) {
      const ph = syncRows.map((_, i) => {
        const b = i * 6;
        return `($${b+1},$${b+2},$${b+3},$${b+4},$${b+5},$${b+6}::jsonb)`;
      }).join(', ');

      await sql(
        `INSERT INTO sync_changes (user_id, table_name, row_id, updated_at, deleted, data)
         VALUES ${ph}`,
        syncRows.flat()
      );

      // Non-blocking silent_sync to user's other active devices
      triggerSilentSyncForUser(userId, source_fcm_token || null).catch((err) => {
        console.error('Silent sync hook error:', err.message);
      });
    }

    res.status(200).json({ accepted, conflicts, skipped });
  } catch (err) {
    console.error('Batch push fatal:', err);
    res.status(500).json({ error: err.message });
  }
});

// ================= PULL =================
app.get('/sync/pull', async (req, res) => {
  const userId = req.auth?.userId;
  if (!userId) return res.status(401).json({ error: 'Unauthorized' });

  const since = Number(req.query.since) || 0;
  const limit = Math.min(Number(req.query.limit) || MAX_BATCH, MAX_BATCH);

  try {
    const rows = await sql(
      `SELECT seq, table_name, row_id, updated_at, deleted, data
       FROM sync_changes
       WHERE user_id = $1 AND seq > $2
       ORDER BY seq ASC
       LIMIT $3`,
      [userId, since, limit + 1]
    );

    const hasMore = rows.length > limit;
    const page = hasMore ? rows.slice(0, limit) : rows;
    const checkpoint = page.length ? Number(page[page.length - 1].seq) : since;

    res.status(200).json({
      changes: page.map(r => ({ table: r.table_name, data: r.data })),
      checkpoint,
      hasMore
    });
  } catch (err) {
    console.error('Pull error:', err);
    res.status(500).json({ error: err.message });
  }
});

// ==========================================
// APP NOTIFICATION ROUTES (CLERK USER JWT)
// ==========================================
app.post('/api/notifications/register-token', requireUser, async (req, res) => {
  const userId = req.auth.userId;
  const {
    fcm_token,
    email = null,
    tier = 'free',
    language = 'en',
    country_code = 'EG',
    app_version = null
  } = req.body || {};

  if (!fcm_token || typeof fcm_token !== 'string') {
    return res.status(400).json({ error: 'Missing fcm_token' });
  }

  try {
    const now = Date.now();
    const id = crypto.randomUUID();
    const resolvedEmail = email || (await resolveVerifiedEmail(req)) || null;

    const rows = await sql(
      `INSERT INTO device_tokens (
         id, "userId", email, fcm_token, tier, language, country_code, app_version, is_active, "createdAt", "updatedAt"
       )
       VALUES ($1, $2, $3, $4, $5, $6, $7, $8, true, $9, $9)
       ON CONFLICT (fcm_token) DO UPDATE SET
         "userId" = EXCLUDED."userId",
         email = COALESCE(EXCLUDED.email, device_tokens.email),
         tier = EXCLUDED.tier,
         language = EXCLUDED.language,
         country_code = EXCLUDED.country_code,
         app_version = COALESCE(EXCLUDED.app_version, device_tokens.app_version),
         is_active = true,
         "updatedAt" = EXCLUDED."updatedAt"
       RETURNING *`,
      [
        id,
        userId,
        resolvedEmail,
        fcm_token.trim(),
        ['free', 'pro'].includes(tier) ? tier : 'free',
        ['en', 'ar'].includes(language) ? language : 'en',
        String(country_code || 'EG').toUpperCase(),
        app_version,
        now
      ]
    );

    res.status(200).json({ ok: true, device: rows[0] });
  } catch (err) {
    console.error('register-token error:', err);
    res.status(500).json({ error: err.message });
  }
});

app.delete('/api/notifications/unregister-token', requireUser, async (req, res) => {
  const userId = req.auth.userId;
  const token = req.body?.fcm_token || req.query?.fcm_token;

  if (!token || typeof token !== 'string') {
    return res.status(400).json({ error: 'Missing fcm_token' });
  }

  try {
    await sql(
      `UPDATE device_tokens
       SET is_active = false, "updatedAt" = $1
       WHERE "userId" = $2 AND fcm_token = $3`,
      [Date.now(), userId, token.trim()]
    );
    res.status(200).json({ ok: true });
  } catch (err) {
    console.error('unregister-token error:', err);
    res.status(500).json({ error: err.message });
  }
});

app.get('/api/notifications/history', requireUser, async (req, res) => {
  const userId = req.auth.userId;

  try {
    const devices = await sql(
      `SELECT tier, language, country_code
       FROM device_tokens
       WHERE "userId" = $1 AND is_active = true
       ORDER BY "updatedAt" DESC
       LIMIT 1`,
      [userId]
    );

    const tier = devices[0]?.tier || 'free';
    const language = devices[0]?.language || 'en';
    const countryCode = devices[0]?.country_code || 'EG';
    const now = Date.now();

    const campaigns = await sql(
      `SELECT id, title, body, type, deep_link, target_audience, target_country, target_language, expires_at, "createdAt"
       FROM push_campaigns
       WHERE status = 'active'
         AND type <> 'silent_sync'
         AND (expires_at IS NULL OR expires_at > $1)
         AND (
           target_audience = 'all'
           OR target_audience = $2
           OR (target_audience = 'user' AND target_user_id = $3)
         )
         AND (target_country = 'all' OR UPPER(target_country) = UPPER($4))
         AND (target_language = 'all' OR LOWER(target_language) = LOWER($5))
       ORDER BY "createdAt" DESC
       LIMIT 50`,
      [now, tier, userId, countryCode, language]
    );

    res.status(200).json({ campaigns });
  } catch (err) {
    console.error('notifications/history error:', err);
    res.status(500).json({ error: err.message });
  }
});

// ==========================================
// ADMIN PUSH ROUTES (2-ADMIN EMAIL + CLERK)
// ==========================================
app.get('/api/admin/push/users', requireAdmin, async (req, res) => {
  const q = String(req.query.q || '').trim().toLowerCase();
  const tier = String(req.query.tier || 'all').trim().toLowerCase();
  const language = String(req.query.language || 'all').trim().toLowerCase();
  const country = String(req.query.country_code || req.query.country || 'all').trim().toUpperCase();
  const activeOnly = req.query.is_active === 'true';

  try {
    const rows = await sql(
      `SELECT id, "userId", email, fcm_token, tier, language, country_code, app_version, is_active, "createdAt", "updatedAt"
       FROM device_tokens
       ORDER BY "updatedAt" DESC
       LIMIT 500`
    );

    const filtered = rows.filter((r) => {
      if (activeOnly && !r.is_active) return false;
      if (tier !== 'all' && String(r.tier || '').toLowerCase() !== tier) return false;
      if (language !== 'all' && String(r.language || '').toLowerCase() !== language) return false;
      if (country !== 'ALL' && String(r.country_code || '').toUpperCase() !== country) return false;
      if (q) {
        const hay = `${r.email || ''} ${r.userId || ''} ${r.country_code || ''}`.toLowerCase();
        if (!hay.includes(q)) return false;
      }
      return true;
    });

    res.status(200).json({ users: filtered, total: filtered.length });
  } catch (err) {
    console.error('admin/push/users error:', err);
    res.status(500).json({ error: err.message });
  }
});

app.get('/api/admin/push/campaigns', requireAdmin, async (req, res) => {
  try {
    const campaigns = await sql(
      `SELECT *
       FROM push_campaigns
       WHERE status <> 'deleted'
       ORDER BY "createdAt" DESC
       LIMIT 200`
    );
    res.status(200).json({ campaigns });
  } catch (err) {
    console.error('admin/push/campaigns error:', err);
    res.status(500).json({ error: err.message });
  }
});

app.post('/api/admin/push/send', requireAdmin, async (req, res) => {
  const {
    title,
    body,
    type: legacyType,
    campaign_type,
    deep_link = null,
    target_audience = 'all',
    target_country = 'all',
    target_language = 'all',
    target_user_id = null,
    expires_at = null
  } = req.body || {};

  const type = String(campaign_type || legacyType || 'announcement').trim() || 'announcement';

  if (!title || !body) {
    return res.status(400).json({ error: 'title and body are required' });
  }

  try {
    const campaignId = crypto.randomUUID();
    const now = Date.now();

    let tokens;
    if (target_audience === 'user') {
      if (!target_user_id) {
        return res.status(400).json({ error: 'target_user_id is required when target_audience is user' });
      }
      tokens = await sql(
        `SELECT fcm_token FROM device_tokens
         WHERE is_active = true AND ("userId" = $1 OR LOWER(email) = LOWER($1))`,
        [String(target_user_id).trim()]
      );
    } else if (target_audience === 'free' || target_audience === 'pro') {
      tokens = await sql(
        `SELECT fcm_token FROM device_tokens
         WHERE is_active = true
           AND LOWER(tier) = LOWER($1)
           AND ($2 = 'all' OR UPPER(country_code) = UPPER($2))
           AND ($3 = 'all' OR LOWER(language) = LOWER($3))`,
        [target_audience, target_country || 'all', target_language || 'all']
      );
    } else {
      tokens = await sql(
        `SELECT fcm_token FROM device_tokens
         WHERE is_active = true
           AND ($1 = 'all' OR UPPER(country_code) = UPPER($1))
           AND ($2 = 'all' OR LOWER(language) = LOWER($2))`,
        [target_country || 'all', target_language || 'all']
      );
    }

    const { sentCount, failedCount } = await dispatchToTokens(tokens, {
      campaignId,
      title,
      body,
      type,
      deep_link: deep_link || '',
      sentAt: String(now)
    });

    const inserted = await sql(
      `INSERT INTO push_campaigns (
         id, title, body, type, deep_link, target_audience, target_country, target_language,
         target_user_id, expires_at, sent_count, failed_count, status, "createdAt"
       )
       VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, $12, 'active', $13)
       RETURNING *`,
      [
        campaignId,
        title,
        body,
        type,
        deep_link || null,
        target_audience,
        target_country || 'all',
        target_language || 'all',
        target_user_id || null,
        expires_at ? Number(expires_at) : null,
        sentCount,
        failedCount,
        now
      ]
    );

    res.status(200).json({ campaign: inserted[0], sent_count: sentCount, failed_count: failedCount });
  } catch (err) {
    console.error('admin/push/send error:', err);
    res.status(500).json({ error: err.message });
  }
});

app.post('/api/admin/push/silent-sync', requireAdmin, async (req, res) => {
  const { target_audience = 'all', target_user_id = null } = req.body || {};

  try {
    const tokens =
      target_audience === 'user' && target_user_id
        ? await sql(
            `SELECT fcm_token FROM device_tokens
             WHERE is_active = true AND ("userId" = $1 OR LOWER(email) = LOWER($1))`,
            [String(target_user_id).trim()]
          )
        : await sql(`SELECT fcm_token FROM device_tokens WHERE is_active = true`);

    const { sentCount, failedCount } = await dispatchToTokens(tokens, {
      campaignId: `sync_${crypto.randomUUID()}`,
      title: '',
      body: '',
      type: 'silent_sync',
      deep_link: '',
      sentAt: String(Date.now())
    });

    res.status(200).json({ ok: true, sent_count: sentCount, failed_count: failedCount });
  } catch (err) {
    console.error('admin/push/silent-sync error:', err);
    res.status(500).json({ error: err.message });
  }
});

app.delete('/api/admin/push/campaigns/:id', requireAdmin, async (req, res) => {
  const { id } = req.params;
  if (!id) return res.status(400).json({ error: 'Missing campaign id' });

  try {
    const updated = await sql(
      `UPDATE push_campaigns
       SET status = 'deleted'
       WHERE id = $1
       RETURNING *`,
      [id]
    );

    if (updated.length === 0) {
      return res.status(404).json({ error: 'Campaign not found' });
    }

    res.status(200).json({ ok: true, campaign: updated[0] });
  } catch (err) {
    console.error('admin/push/campaigns/:id delete error:', err);
    res.status(500).json({ error: err.message });
  }
});

// ==========================================
// ADMIN LOGIN AUDIT ROUTES
// ==========================================
app.post('/api/admin/login-audit', requireAdmin, async (req, res) => {
  try {
    const id = crypto.randomUUID();
    const userId = req.auth.userId;
    const email = req.adminEmail;
    const now = Date.now();
    const userAgent = String(req.headers['user-agent'] || '').slice(0, 500) || null;

    await sql(
      `INSERT INTO studio_login_audits (id, clerk_user_id, email, logged_in_at, user_agent)
       VALUES ($1, $2, $3, $4, $5)`,
      [id, userId, email, now, userAgent]
    );

    const counts = await sql(
      `SELECT email, COUNT(*)::int AS login_count, MAX(logged_in_at) AS last_login_at
       FROM studio_login_audits
       GROUP BY email
       ORDER BY login_count DESC`
    );

    res.status(200).json({ ok: true, id, logged_in_at: now, counts });
  } catch (err) {
    console.error('admin/login-audit post error:', err);
    res.status(500).json({ error: err.message });
  }
});

app.get('/api/admin/login-audits', requireAdmin, async (req, res) => {
  try {
    const limit = Math.min(Number(req.query.limit) || 50, 200);

    const counts = await sql(
      `SELECT email, COUNT(*)::int AS login_count, MAX(logged_in_at) AS last_login_at
       FROM studio_login_audits
       GROUP BY email
       ORDER BY login_count DESC`
    );

    const logs = await sql(
      `SELECT id, clerk_user_id, email, logged_in_at, user_agent
       FROM studio_login_audits
       ORDER BY logged_in_at DESC
       LIMIT $1`,
      [limit]
    );

    res.status(200).json({ counts, logs });
  } catch (err) {
    console.error('admin/login-audits get error:', err);
    res.status(500).json({ error: err.message });
  }
});

export default app;
