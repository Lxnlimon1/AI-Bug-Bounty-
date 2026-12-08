package com.example.domain.scanner

import com.example.domain.model.FindingSeverity
import com.example.domain.model.ProgramPlatform
import com.example.domain.model.ResearchProgram
import com.example.domain.model.VerificationStatus
import com.example.domain.model.VulnerabilityFinding
import com.example.domain.scope.AuthorizationDecision
import com.example.domain.scope.ScopeAuthorizationEngine
import com.example.domain.scope.TestingTechnique
import com.example.security.EncryptedKeyVault
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

data class ReconSummary(
    val normalizedTargetUrl: String,
    val httpStatus: Int,
    val tlsVersion: String,
    val cipherSuite: String,
    val detectedTech: List<String>,
    val securityTxtPresent: Boolean,
    val robotsEndpoints: List<String>,
    val redirectBlockedReason: String?
)

data class PassiveScanOutcome(
    val recon: ReconSummary?,
    val observations: List<VulnerabilityFinding>,
    val blockedReason: String? = null,
    val summaryText: String
)

class SafePassiveScanner(
    private val scopeEngine: ScopeAuthorizationEngine,
    private val providedClient: OkHttpClient? = null
) {
    private val httpClient: OkHttpClient by lazy {
        providedClient ?: OkHttpClient.Builder()
            .followRedirects(false)
            .followSslRedirects(false)
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    suspend fun runPassiveInspection(
        rawTargetUrl: String,
        program: ResearchProgram,
        isEmergencyStopped: () -> Boolean
    ): PassiveScanOutcome = withContext(Dispatchers.IO) {
        if (isEmergencyStopped()) {
            return@withContext PassiveScanOutcome(
                recon = null,
                observations = emptyList(),
                blockedReason = "Emergency Stop is active.",
                summaryText = "Halted by Emergency Stop before execution."
            )
        }

        val authDecision = scopeEngine.evaluateAuthorization(
            rawTargetUrl = rawTargetUrl,
            program = program,
            technique = TestingTechnique.PASSIVE_HEADERS,
            isEmergencyStopped = isEmergencyStopped(),
            consumeRateQuota = true
        )

        if (authDecision is AuthorizationDecision.Denied) {
            return@withContext PassiveScanOutcome(
                recon = null,
                observations = emptyList(),
                blockedReason = "${authDecision.reason.name}: ${authDecision.message}",
                summaryText = "Blocked by Authorization Engine: ${authDecision.message}"
            )
        }

        val authorized = authDecision as AuthorizationDecision.Authorized
        val targetUrl = authorized.target.normalizedUrl
        val observations = mutableListOf<VulnerabilityFinding>()

        try {
            currentCoroutineContext().ensureActive()
            val primaryRequest = Request.Builder()
                .url(targetUrl)
                .get()
                .header("User-Agent", "BountyScope-PassiveInspector/1.0")
                .build()

            var statusCode = 0
            var tlsVersion = "None (HTTP)"
            var cipherSuite = "N/A"
            val detectedTech = linkedSetOf<String>()
            var redirectBlockedReason: String? = null

            httpClient.newCall(primaryRequest).execute().use { response ->
                statusCode = response.code
                response.handshake?.let { hs ->
                    tlsVersion = hs.tlsVersion.javaName
                    cipherSuite = hs.cipherSuite.javaName
                }

                if (response.isRedirect) {
                    val location = response.header("Location").orEmpty()
                    if (location.isNotBlank()) {
                        val redirectCheck = scopeEngine.validateRedirect(
                            originalUrl = targetUrl,
                            redirectLocation = location,
                            program = program,
                            technique = TestingTechnique.PASSIVE_HEADERS,
                            isEmergencyStopped = isEmergencyStopped()
                        )
                        if (redirectCheck is AuthorizationDecision.Denied) {
                            redirectBlockedReason = "Redirect blocked (${redirectCheck.reason.name}): $location"
                        }
                    }
                }

                val headers = response.headers
                headers["Server"]?.takeIf { it.isNotBlank() }?.let { detectedTech.add("Server: $it") }
                headers["X-Powered-By"]?.takeIf { it.isNotBlank() }?.let { detectedTech.add("PoweredBy: $it") }
                headers["Via"]?.takeIf { it.isNotBlank() }?.let { detectedTech.add("Proxy: $it") }

                observations.addAll(
                    analyzeHeadersPassively(
                        targetUrl = targetUrl,
                        program = program,
                        isHttps = authorized.target.scheme == "https",
                        statusCode = statusCode,
                        headerLookup = { name -> headers[name] },
                        setCookies = headers.values("Set-Cookie")
                    )
                )
            }

            if (isEmergencyStopped()) {
                return@withContext PassiveScanOutcome(
                    recon = null,
                    observations = observations,
                    blockedReason = "Emergency Stop triggered mid-scan.",
                    summaryText = "Cancelled mid-scan by Emergency Stop."
                )
            }

            val baseOrigin = "${authorized.target.scheme}://${authorized.target.host}" +
                if ((authorized.target.scheme == "https" && authorized.target.port == 443) ||
                    (authorized.target.scheme == "http" && authorized.target.port == 80)
                ) "" else ":${authorized.target.port}"

            val securityTxtPresent = checkPassiveFileExists(
                "$baseOrigin/.well-known/security.txt",
                program,
                isEmergencyStopped
            )
            val robotsEndpoints = fetchRobotsPaths(
                "$baseOrigin/robots.txt",
                program,
                isEmergencyStopped
            )

            val sensitiveRobots = robotsEndpoints.filter { path ->
                SENSITIVE_PATH_TOKENS.any { token -> path.contains(token, ignoreCase = true) }
            }
            if (sensitiveRobots.isNotEmpty()) {
                observations.add(
                    VulnerabilityFinding(
                        userId = program.userId,
                        programId = program.id,
                        title = "Sensitive Paths Disclosed in robots.txt",
                        affectedAsset = "$baseOrigin/robots.txt",
                        category = "Information Disclosure",
                        severity = FindingSeverity.MEDIUM.name,
                        verificationStatus = VerificationStatus.LIKELY.name,
                        cvssScore = 4.8,
                        cvssVector = "CVSS:4.0/AV:N/AC:L/AT:N/PR:N/UI:N/VC:L/VI:N/VA:N/SC:N/SI:N/SA:N",
                        summary = "robots.txt lists potentially sensitive endpoints (${sensitiveRobots.take(4).joinToString(", ")}).",
                        preconditions = "Endpoints are accessible without strong authentication or IP allowlisting.",
                        reproductionSteps = "1. Fetch $baseOrigin/robots.txt.\n2. Review Disallow directives for sensitive paths.",
                        safePoc = "curl -s \"$baseOrigin/robots.txt\"",
                        actualResult = "Observed paths: ${sensitiveRobots.take(6).joinToString(", ")}",
                        expectedResult = "Sensitive internal routes should not be enumerated publicly in robots.txt.",
                        impact = "Reveals administrative, backup, or API attack surface paths to attackers.",
                        evidence = EncryptedKeyVault.redactSecrets("robots.txt sensitive hints: ${sensitiveRobots.take(5).joinToString(", ")}"),
                        remediation = "Enforce server-side authentication on sensitive routes and remove internal path hints from robots.txt.",
                        aiReviewNote = "Verify manually whether these paths expose unauthenticated functionality before reporting."
                    )
                )
            }

            val recon = ReconSummary(
                normalizedTargetUrl = targetUrl,
                httpStatus = statusCode,
                tlsVersion = tlsVersion,
                cipherSuite = cipherSuite,
                detectedTech = detectedTech.toList(),
                securityTxtPresent = securityTxtPresent,
                robotsEndpoints = robotsEndpoints,
                redirectBlockedReason = redirectBlockedReason
            )

            val modeLabel = if (program.platformEnum() == ProgramPlatform.SAFE_LAB) "Safe Lab" else "Passive"
            PassiveScanOutcome(
                recon = recon,
                observations = observations.sortedByDescending { it.cvssScore },
                summaryText = "$modeLabel scan finished ($targetUrl • HTTP $statusCode • ${observations.size} issues found)."
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            PassiveScanOutcome(
                recon = null,
                observations = emptyList(),
                blockedReason = e.localizedMessage ?: "Network inspection failed.",
                summaryText = "Inspection failed: ${e.localizedMessage ?: "Connection error"}"
            )
        }
    }

    internal fun analyzeHeadersPassively(
        targetUrl: String,
        program: ResearchProgram,
        isHttps: Boolean,
        statusCode: Int,
        headerLookup: (String) -> String?,
        setCookies: List<String>
    ): List<VulnerabilityFinding> {
        val list = mutableListOf<VulnerabilityFinding>()

        // 1. CORS wildcard + credentials
        val acao = headerLookup("Access-Control-Allow-Origin")?.trim()
        val acac = headerLookup("Access-Control-Allow-Credentials")?.trim()
        if (acao == "*" && acac.equals("true", ignoreCase = true)) {
            list.add(
                VulnerabilityFinding(
                    userId = program.userId,
                    programId = program.id,
                    title = "Permissive CORS Policy with Credentials Enabled",
                    affectedAsset = targetUrl,
                    category = "API Security Misconfiguration",
                    severity = FindingSeverity.HIGH.name,
                    verificationStatus = VerificationStatus.LIKELY.name,
                    cvssScore = 7.1,
                    cvssVector = "CVSS:4.0/AV:N/AC:L/AT:N/PR:N/UI:P/VC:H/VI:N/VA:N/SC:N/SI:N/SA:N",
                    summary = "Response returns Access-Control-Allow-Origin: * alongside Access-Control-Allow-Credentials: true.",
                    preconditions = "Endpoint serves authenticated responses and client sends Origin header.",
                    reproductionSteps = "1. Send passive GET request to $targetUrl.\n2. Inspect CORS response headers.",
                    safePoc = "curl -sI \"$targetUrl\" | grep -i access-control-allow",
                    actualResult = "ACAO: * with ACAC: true",
                    expectedResult = "CORS allows explicit trusted origins only.",
                    impact = "May allow malicious sites to read sensitive user/API data across origins.",
                    evidence = EncryptedKeyVault.redactSecrets("ACAO=$acao | ACAC=$acac"),
                    remediation = "Restrict Access-Control-Allow-Origin to an explicit allowlist of trusted origins.",
                    aiReviewNote = "Verify whether authenticated endpoints reflect arbitrary origins before reporting."
                )
            )
        }

        // 2. Missing Content-Security-Policy (CSP)
        val csp = headerLookup("Content-Security-Policy").orEmpty()
        if (csp.isBlank()) {
            list.add(
                VulnerabilityFinding(
                    userId = program.userId,
                    programId = program.id,
                    title = "Missing Content-Security-Policy (CSP) Protection",
                    affectedAsset = targetUrl,
                    category = "Cross-Site Scripting Defense",
                    severity = FindingSeverity.MEDIUM.name,
                    verificationStatus = VerificationStatus.LIKELY.name,
                    cvssScore = 5.2,
                    cvssVector = "CVSS:4.0/AV:N/AC:L/AT:N/PR:N/UI:P/VC:L/VI:L/VA:N/SC:N/SI:N/SA:N",
                    summary = "No Content-Security-Policy header was returned (HTTP $statusCode), leaving inline script execution unrestricted.",
                    preconditions = "Application renders HTML or third-party scripts in browser.",
                    reproductionSteps = "1. Send passive GET to $targetUrl.\n2. Verify Content-Security-Policy header is absent.",
                    safePoc = "curl -sI \"$targetUrl\" | grep -i content-security-policy",
                    actualResult = "Content-Security-Policy header missing.",
                    expectedResult = "Strict Content-Security-Policy limiting script-src and frame-ancestors.",
                    impact = "Increases XSS blast radius (session token theft and unauthorized DOM actions) if an injection flaw exists.",
                    evidence = EncryptedKeyVault.redactSecrets("URL=$targetUrl | HTTP=$statusCode | CSP=missing"),
                    remediation = "Deploy a strict Content-Security-Policy with nonce/hash script-src and object-src 'none'.",
                    aiReviewNote = "Check program policy; standalone missing CSP is often informational unless paired with XSS."
                )
            )
        }

        // 3. Clickjacking exposure (X-Frame-Options & CSP frame-ancestors missing)
        val xfo = headerLookup("X-Frame-Options").orEmpty()
        val hasFrameAncestors = csp.contains("frame-ancestors", ignoreCase = true)
        if (xfo.isBlank() && !hasFrameAncestors) {
            list.add(
                VulnerabilityFinding(
                    userId = program.userId,
                    programId = program.id,
                    title = "Clickjacking Exposure (Missing Frame Protection)",
                    affectedAsset = targetUrl,
                    category = "UI Redressing / Clickjacking",
                    severity = FindingSeverity.MEDIUM.name,
                    verificationStatus = VerificationStatus.LIKELY.name,
                    cvssScore = 4.3,
                    cvssVector = "CVSS:4.0/AV:N/AC:L/AT:N/PR:N/UI:A/VC:N/VI:L/VA:N/SC:N/SI:N/SA:N",
                    summary = "Neither X-Frame-Options nor CSP frame-ancestors is configured on $targetUrl.",
                    preconditions = "Page contains state-changing actions or sensitive authenticated UI.",
                    reproductionSteps = "1. Inspect headers on $targetUrl.\n2. Confirm X-Frame-Options and CSP frame-ancestors are absent.",
                    safePoc = "curl -sI \"$targetUrl\" | grep -iE 'x-frame-options|frame-ancestors'",
                    actualResult = "Page can be embedded inside third-party <iframe> elements.",
                    expectedResult = "X-Frame-Options: DENY or CSP frame-ancestors 'self'.",
                    impact = "Attackers could trick signed-in users into clicking hidden buttons via transparent iframes.",
                    evidence = EncryptedKeyVault.redactSecrets("URL=$targetUrl | X-Frame-Options=missing | frame-ancestors=missing"),
                    remediation = "Add Content-Security-Policy: frame-ancestors 'none' (or 'self') and X-Frame-Options: DENY.",
                    aiReviewNote = "Confirm sensitive actions exist on this route before submitting."
                )
            )
        }

        // 4. Insecure Cookies
        val insecureCookies = setCookies.filter { cookie ->
            val lower = cookie.lowercase()
            (isHttps && !lower.contains("secure")) || !lower.contains("httponly")
        }
        if (insecureCookies.isNotEmpty()) {
            list.add(
                VulnerabilityFinding(
                    userId = program.userId,
                    programId = program.id,
                    title = "Session Cookie Missing Secure or HttpOnly Flag",
                    affectedAsset = targetUrl,
                    category = "Session Management",
                    severity = FindingSeverity.MEDIUM.name,
                    verificationStatus = VerificationStatus.UNVERIFIED.name,
                    cvssScore = 4.1,
                    cvssVector = "CVSS:4.0/AV:N/AC:H/AT:P/PR:N/UI:A/VC:L/VI:L/VA:N/SC:N/SI:N/SA:N",
                    summary = "${insecureCookies.size} Set-Cookie header(s) omit Secure or HttpOnly flags.",
                    preconditions = "Affected cookie carries session, auth, or CSRF-sensitive state.",
                    reproductionSteps = "1. Inspect Set-Cookie headers returned by $targetUrl.\n2. Confirm missing Secure/HttpOnly flags.",
                    safePoc = "curl -sI \"$targetUrl\" | grep -i set-cookie",
                    actualResult = "Observed ${insecureCookies.size} Set-Cookie header(s) without Secure or HttpOnly.",
                    expectedResult = "Session cookies enforce Secure, HttpOnly, and SameSite attributes.",
                    impact = "Session cookies may be readable via JavaScript (XSS) or transmitted over unencrypted HTTP.",
                    evidence = EncryptedKeyVault.redactSecrets("Insecure cookie count=${insecureCookies.size}"),
                    remediation = "Set Secure, HttpOnly, and SameSite=Lax/Strict on all session cookies.",
                    aiReviewNote = "Verify cookie sensitivity manually; non-session preference cookies are usually out of scope."
                )
            )
        }

        // 5. Missing HSTS on HTTPS
        if (isHttps && headerLookup("Strict-Transport-Security").isNullOrBlank()) {
            list.add(
                VulnerabilityFinding(
                    userId = program.userId,
                    programId = program.id,
                    title = "Missing Strict-Transport-Security (HSTS) Header",
                    affectedAsset = targetUrl,
                    category = "Transport Security",
                    severity = FindingSeverity.LOW.name,
                    verificationStatus = VerificationStatus.UNVERIFIED.name,
                    cvssScore = 2.7,
                    cvssVector = "CVSS:4.0/AV:N/AC:H/AT:P/PR:N/UI:A/VC:L/VI:N/VA:N/SC:N/SI:N/SA:N",
                    summary = "Passive HTTPS inspection observed no Strict-Transport-Security header (HTTP $statusCode).",
                    preconditions = "Victim initiates unencrypted HTTP request prior to HSTS preload.",
                    reproductionSteps = "1. Send passive GET request to $targetUrl.\n2. Confirm Strict-Transport-Security is absent.",
                    safePoc = "curl -sI \"$targetUrl\" | grep -i strict-transport-security",
                    actualResult = "HTTP $statusCode response did not include Strict-Transport-Security.",
                    expectedResult = "HTTPS responses include Strict-Transport-Security: max-age=31536000; includeSubDomains.",
                    impact = "Increases exposure to SSL-stripping downgrade attacks on hostile networks.",
                    evidence = EncryptedKeyVault.redactSecrets("URL=$targetUrl | HTTP=$statusCode | HSTS=missing"),
                    remediation = "Configure Strict-Transport-Security with max-age>=31536000 and includeSubDomains.",
                    aiReviewNote = "Verify program policy before submitting standalone header findings."
                )
            )
        }

        // 6. Missing X-Content-Type-Options
        val xcto = headerLookup("X-Content-Type-Options")?.trim()
        if (!xcto.equals("nosniff", ignoreCase = true)) {
            list.add(
                VulnerabilityFinding(
                    userId = program.userId,
                    programId = program.id,
                    title = "Missing X-Content-Type-Options: nosniff",
                    affectedAsset = targetUrl,
                    category = "Security Misconfiguration",
                    severity = FindingSeverity.LOW.name,
                    verificationStatus = VerificationStatus.UNVERIFIED.name,
                    cvssScore = 2.4,
                    cvssVector = "CVSS:4.0/AV:N/AC:H/AT:P/PR:N/UI:P/VC:N/VI:L/VA:N/SC:N/SI:N/SA:N",
                    summary = "Response omits X-Content-Type-Options: nosniff, allowing browser MIME-type sniffing.",
                    preconditions = "User-uploaded or dynamic content is served from the same origin.",
                    reproductionSteps = "1. Fetch headers from $targetUrl.\n2. Check X-Content-Type-Options.",
                    safePoc = "curl -sI \"$targetUrl\" | grep -i x-content-type-options",
                    actualResult = "X-Content-Type-Options header is '${xcto ?: "missing"}'.",
                    expectedResult = "X-Content-Type-Options: nosniff",
                    impact = "Browsers may misinterpret non-executable responses as active scripts.",
                    evidence = EncryptedKeyVault.redactSecrets("URL=$targetUrl | XCTO=${xcto ?: "missing"}"),
                    remediation = "Send X-Content-Type-Options: nosniff on all HTTP responses.",
                    aiReviewNote = "Low severity hardening signal; check if file uploads exist on this host."
                )
            )
        }

        // 7. Technology / Version Disclosure
        val serverBanner = headerLookup("Server")?.trim().orEmpty()
        val poweredBy = headerLookup("X-Powered-By")?.trim().orEmpty()
        if (serverBanner.any { it.isDigit() } || poweredBy.isNotBlank()) {
            list.add(
                VulnerabilityFinding(
                    userId = program.userId,
                    programId = program.id,
                    title = "Server & Framework Version Disclosure",
                    affectedAsset = targetUrl,
                    category = "Information Disclosure",
                    severity = FindingSeverity.LOW.name,
                    verificationStatus = VerificationStatus.LIKELY.name,
                    cvssScore = 2.1,
                    cvssVector = "CVSS:4.0/AV:N/AC:L/AT:N/PR:N/UI:N/VC:L/VI:N/VA:N/SC:N/SI:N/SA:N",
                    summary = "Response headers expose backend software banner (${listOf(serverBanner, poweredBy).filter { it.isNotBlank() }.joinToString(" / ")}).",
                    preconditions = "Publicly reachable HTTP endpoint.",
                    reproductionSteps = "1. Send passive GET request to $targetUrl.\n2. Inspect Server and X-Powered-By headers.",
                    safePoc = "curl -sI \"$targetUrl\" | grep -iE 'server:|x-powered-by:'",
                    actualResult = "Headers reveal Server='$serverBanner', X-Powered-By='$poweredBy'.",
                    expectedResult = "Strip exact software versions from public response headers.",
                    impact = "Helps attackers fingerprint exact software versions for known CVE lookup.",
                    evidence = EncryptedKeyVault.redactSecrets("Server=$serverBanner | X-Powered-By=$poweredBy"),
                    remediation = "Remove X-Powered-By and minimize Server version banners at reverse proxy.",
                    aiReviewNote = "Informational unless matched against a verified vulnerable software version."
                )
            )
        }

        return list
    }

    private fun checkPassiveFileExists(
        url: String,
        program: ResearchProgram,
        isEmergencyStopped: () -> Boolean
    ): Boolean {
        val decision = scopeEngine.evaluateAuthorization(
            url,
            program,
            TestingTechnique.PASSIVE_CONFIG,
            isEmergencyStopped(),
            consumeRateQuota = true
        )
        if (decision !is AuthorizationDecision.Authorized) return false
        return try {
            val req = Request.Builder().url(decision.target.normalizedUrl).get().build()
            httpClient.newCall(req).execute().use { it.code == 200 }
        } catch (_: Exception) {
            false
        }
    }

    private fun fetchRobotsPaths(
        url: String,
        program: ResearchProgram,
        isEmergencyStopped: () -> Boolean
    ): List<String> {
        val decision = scopeEngine.evaluateAuthorization(
            url,
            program,
            TestingTechnique.PASSIVE_CONFIG,
            isEmergencyStopped(),
            consumeRateQuota = true
        )
        if (decision !is AuthorizationDecision.Authorized) return emptyList()
        return try {
            val req = Request.Builder().url(decision.target.normalizedUrl).get().build()
            httpClient.newCall(req).execute().use { resp ->
                if (resp.code != 200) return emptyList()
                val text = resp.body?.string().orEmpty().take(16_000)
                text.lines()
                    .map { it.trim() }
                    .filter { it.startsWith("Disallow:", ignoreCase = true) || it.startsWith("Allow:", ignoreCase = true) }
                    .map { it.substringAfter(":").trim() }
                    .filter { it.isNotBlank() }
                    .distinct()
                    .take(12)
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private companion object {
        val SENSITIVE_PATH_TOKENS = listOf("admin", "backup", "api", "config", ".env", ".git", "swagger", "graphql", "internal", "debug")
    }
}
