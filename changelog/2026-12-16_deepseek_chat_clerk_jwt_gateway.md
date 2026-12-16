# Changelog — 2026-12-16 (DeepSeek Chat Migration & Clerk JWT AI Gateway Auth)

## Summary
Switched Piggy AI chat requests exclusively to DeepSeek (`deepseek-chat`) via the Cloudflare Worker gateway (`piggy-ai-gateway`), replaced hardcoded/Groq client credentials with live Clerk session JWT authentication and automatic `401` token refresh retries, and added unit tests covering the new gateway flow.

---

## Changes

### 1. Authenticated DeepSeek Gateway Client (`ai/AiChatRepository.kt`, `ai/AiChatModels.kt`, `ai/AiChatViewModel.kt`)
- **`ai/AiChatRepository.kt`**:
  - Removed `BuildConfig.GROQ_API_KEY`, legacy Cloudflare Llama models (`@cf/meta/llama-3.1-8b-instruct-fp8`, `@cf/meta/llama-3.1-8b-instruct-fast`), `"DUMMY_KEY_CF"`, and direct `api.groq.com` fallback targets.
  - Added live Clerk session JWT retrieval (`Clerk.sessionFlow.value?.fetchToken(GetTokenOptions(...))`) in both `streamAiResponse()` and `streamAgentRound()`, failing fast with a sign-in prompt if no session is active.
  - Added automatic one-time `skipCache = true` Clerk JWT force-refresh and retry when the gateway returns `401 Unauthorized`, plus clean `401`/`403` session error handling.
  - Set target model to `deepseek-chat` and preserved streaming SSE + `<tool_call>` + `tool_calls` agent support.
- **`ai/AiChatModels.kt`**: Updated `GroqRequest.model` default to `"deepseek-chat"`.
- **`ai/AiChatViewModel.kt`**: Updated default `_selectedModel` state to `"deepseek-chat"`.

### 2. Configuration Cleanup (`.env.example`)
- Removed unused `GROQ_API_KEY=YOUR_GROQ_API_KEY` from `.env.example` so no client-side LLM API key is expected by the Android build.

### 3. Tests
- **`app/src/test/java/com/oryno/piggy_ledger/ai/AiChatDeepSeekGatewayTest.kt`**: Added Robolectric + OkHttp interceptor tests verifying Clerk JWT Bearer headers, `"deepseek-chat"` request payloads, SSE streaming, automatic `401` token force-refresh retry, and fast failure when signed out.
