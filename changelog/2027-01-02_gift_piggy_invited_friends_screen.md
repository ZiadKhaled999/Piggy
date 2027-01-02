# 2027-01-02 — Gift Piggy Invited Friends Button & Screen

**Version:** `4.4.25.2027.01.02`

## Summary

- **[New]** Added a minimalist circular **Invited Friends** icon button right next to the ticket **Gift** button inside `GiftPiggyCard` (RTL-mirrored, subtle press feedback, and accessible `48.dp` touch overlays for both buttons).
- **[New]** Added the online-only, minimalist **Invited Friends** screen (`InvitedUsersScreen`) opened from `AboutScreen`, displaying each invited friend's name, circular profile picture (with pastel initials fallback), subtle status pill, and live count badge.
- **[New]** Designed responsive empty, offline, signed-out, loading skeleton shimmer, and error states scaling cleanly down to `320dp` phones and large system font scales (`values/strings.xml` + `values-ar/strings.xml`).
- **[New]** Added `GET /api/referrals/invited` (`ApiClient.fetchInvitedUsers`, `InvitedUserDto`, `InvitedUsersResponse`) for live online-only fetching with no local DB caching.

## Verification Checklist

- Open **About → Gift Piggy card**, tap to drop the lid, and confirm the circular friends icon button sits cleanly beside the **Gift** ticket button in both EN and AR.
- Tap the friends icon button while online, offline, signed out, with 0 invites, and with multiple invites to verify skeleton loading, empty state CTA, avatars/initials fallback, and responsive `320dp` layout.
