# kanto-jobs-backend

The admin account `jonel@kantojobs.ph` (ROLE_ADMIN) is seeded on every startup by `DataSeeder`. No QA/demo accounts (`qa.client.*` / `qa.gigster.*`) are seeded.

Voice transcript AI polishing is optional. Configure `AI_POLISH_URL` with an OpenAI-compatible chat-completions URL, and set `AI_POLISH_API_KEY` and `AI_POLISH_MODEL`. If the URL or key is unset, the endpoint returns the locally cleaned text unchanged.
