

package airlinesystem.utils;

/**
 * Settings for the AI chat assistant on the passenger dashboard.
 *
 * Uses Google's Gemini API, which has a genuinely FREE tier - no credit
 * card required to get started (unlike Anthropic/OpenAI, which require billing).
 *
 * IMPORTANT: fill in API_KEY before the assistant will work.
 *   1. Go to https://aistudio.google.com (log in with any Google account).
 *   2. Click "Get API key" (top-left or under your profile).
 *   3. Click "Create API key" - it appears immediately, starts with "AIza...".
 *   4. Paste it below. Treat it like a password - never commit it to a
 *      public repo.
 *
 * The free tier has rate limits (roughly 15 requests/minute, a daily cap
 * that resets every 24h) - plenty for a school project or demo, but if you
 * ever need more, Google shows current limits at
 * https://ai.google.dev/gemini-api/docs/rate-limits
 */
public final class AiConfig {

    
    public static final String API_KEY = System.getenv("GEMINI_API_KEY");

    // A small, fast, free-tier-eligible model. See
    // https://ai.google.dev/gemini-api/docs/models for current options.
    public static final String MODEL = "gemini-3.6-flash";

    public static final int MAX_OUTPUT_TOKENS = 4096;

    private AiConfig() {}
}