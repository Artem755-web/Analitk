ANALITIK DASHBOARD INTEGRATION

1. Dashboard UI: src/main/resources/static/index.html
2. Dashboard browser logic: src/main/resources/static/js/dashboard.js
3. Dashboard JSON API: src/main/java/com/example/Analitik/controller/DashboardController.java
4. JWT filter: src/main/java/com/example/Analitik/security/JwtAuthenticationFilter.java
5. Security chain: src/main/java/com/example/Analitik/security/SecurityConfig.java
6. Login API: src/main/java/com/example/Analitik/controller/AuthController.java

Run Spring Boot and open http://localhost:8080/ . Sign in using a registered user.
The browser stores the JWT in localStorage and sends it as Authorization: Bearer <token>.
The dashboard API chooses the first company assigned to the authenticated user, or accepts a companyId query parameter only if that company belongs to the user.

Required environment variables:
JWT_SECRET       Base64-encoded secret with at least 32 decoded bytes
JWT_EXPIRATION  Optional, milliseconds; default 36000000 (10 hours)
OPENAI_API_KEY  Your OpenAI API key
GEMINI_API_KEY  Your Gemini API key

Security changes: JWTAuthenticationFilter is now a Spring component and is registered before UsernamePasswordAuthenticationFilter. It uses the same JJWT-based JWTService that issues tokens. CustomUserDetailsService now returns ROLE_USER / ROLE_ADMIN authorities.

IMPORTANT: The supplied application.yaml contained API keys. They were replaced with environment-variable references in this integrated copy. Revoke/rotate the exposed keys in the provider dashboards and set new values as environment variables.

The uploaded source project already contains unrelated compilation issues (for example an unfinished getTransactionsByDateRange method and several repository/entity declarations). This bundle integrates the dashboard and corrects the JWT wiring, but it is not represented as a verified successful full Maven build. Those existing issues must be fixed before the entire app can run.
