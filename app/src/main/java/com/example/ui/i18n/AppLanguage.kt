package com.example.ui.i18n

import android.content.Context
import androidx.compose.runtime.compositionLocalOf
import com.example.domain.model.VulnerabilityFinding
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AppLanguage(
    val code: String,
    val nativeName: String,
    val shortChip: String,
    val aiInstructionName: String
) {
    BN("bn", "বাংলা", "বাং", "Bengali (বাংলা)"),
    EN("en", "English", "EN", "English"),
    ES("es", "Español", "ES", "Spanish (Español)");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: BN
    }
}

class LanguagePreferenceStore(context: Context) {
    private val prefs by lazy {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private val _language = MutableStateFlow(loadInitial())
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    private fun loadInitial(): AppLanguage =
        AppLanguage.fromCode(prefs.getString(KEY_LANG, AppLanguage.BN.code))

    fun setLanguage(lang: AppLanguage) {
        _language.value = lang
        prefs.edit().putString(KEY_LANG, lang.code).apply()
    }

    private companion object {
        const val PREFS_NAME = "bountyscope_ui_prefs"
        const val KEY_LANG = "app_language"
    }
}

data class AppStrings(
    val appName: String,
    val navScanner: String,
    val navPrograms: String,
    val navFindings: String,
    val navControl: String,
    val emergencyStop: String,
    val emergencyResume: String,
    val languageLabel: String,
    // Auth
    val authTagline: String,
    val authSubtitle: String,
    val authBullet1Title: String,
    val authBullet1Sub: String,
    val authBullet2Title: String,
    val authBullet2Sub: String,
    val authBullet3Title: String,
    val authBullet3Sub: String,
    val signInWithGoogle: String,
    val signOut: String,
    // Radar Scanner
    val scannerEyebrow: String,
    val scannerHeadline: String,
    val urlInputLabel: String,
    val permissionCheckbox: String,
    val scanButton: String,
    val scanningButton: String,
    val damageSuffix: String,
    val aiSummaryTitle: String,
    val bugListTitle: String,
    val sortedByDamage: String,
    val whyHappenedLabel: String,
    val howToFixLabel: String,
    val openDetailsLink: String,
    val emptyHealthy: String,
    val howToUseTitle: String,
    val howToUseSteps: String,
    val securityTxtYes: String,
    val securityTxtNo: String,
    val totalBugsFormat: (count: Int, http: Int, tls: String) -> String,
    val riskVerdictFor: (percent: Int) -> String,
    // Findings screen
    val findingsHeader: String,
    val findingsSubheader: String,
    val addFindingBtn: String,
    val allFilterLabel: String,
    val emptyFindingsText: String,
    val openWorkspaceBtn: String,
    // Programs screen
    val progTabMy: String,
    val progTabDiscover: String,
    val progTabParser: String,
    val myProgramsTitle: String,
    val myProgramsSub: String,
    val addProgramBtn: String,
    val emptyProgramsText: String,
    val approvedActiveText: String,
    val approvalOffText: String,
    // Control Hub
    val controlTabAi: String,
    val controlTabScope: String,
    val controlTabAudit: String,
    val languageCardTitle: String,
    val languageCardSub: String,
    // Finding Workspace Dialog
    val wsRootCauseTitle: String,
    val wsHowToFixTitle: String,
    val wsPipelineTitle: String,
    val wsCrossReviewBtn: String,
    val wsCvssTitle: String,
    val wsSaveCvssBtn: String,
    val wsQcTitle: String,
    val wsQcAllPassed: String,
    val wsHumanApproved: String,
    val wsRequireApproval: String,
    val wsCopy: String,
    val wsShare: String,
    val wsClose: String
)

val LocalAppLanguage = compositionLocalOf { AppLanguage.BN }
val LocalAppStrings = compositionLocalOf { stringsFor(AppLanguage.BN) }

fun stringsFor(lang: AppLanguage): AppStrings = when (lang) {
    AppLanguage.BN -> AppStrings(
        appName = "BountyScope",
        navScanner = "বাগ স্ক্যান",
        navPrograms = "প্রোগ্রাম",
        navFindings = "রিপোর্ট",
        navControl = "AI ও সেটিংস",
        emergencyStop = "STOP",
        emergencyResume = "চালু করুন",
        languageLabel = "ভাষা",
        authTagline = "ওয়েবসাইটের নিরাপত্তা দুর্বলতা ও ক্ষতির স্কোর বের করুন",
        authSubtitle = "ওয়েবসাইটের লিংক দিন, অনুমোদিত প্যাসিভ স্ক্যানে সম্ভাব্য বাগ, কেন হয়েছে ও সমাধানের নির্দেশনা দেখুন।",
        authBullet1Title = "১. লিংক দিয়ে সরাসরি স্ক্যান",
        authBullet1Sub = "অনুমোদিত ওয়েবসাইটের URL দিলে নিরাপদ প্যাসিভ স্ক্যান হবে।",
        authBullet2Title = "২. কেন হয়েছে ও সমাধানের নির্দেশনা",
        authBullet2Sub = "প্রতিটি বাগ কেন তৈরি হয়েছে এবং ধাপে ধাপে কীভাবে সলভ করবেন তা দেখাবে।",
        authBullet3Title = "৩. ক্ষতির % স্কোর ও AI রিপোর্ট",
        authBullet3Sub = "প্রতিটি বাগে সাইটের কত % ক্ষতি হতে পারে তা গ্রাফে দেখাবে।",
        signInWithGoogle = "Google দিয়ে শুরু করুন",
        signOut = "সাইন আউট",
        scannerEyebrow = "WEBSITE BUG RADAR",
        scannerHeadline = "লিংক দিয়ে ওয়েবসাইটের বাগ খুঁজুন",
        urlInputLabel = "ওয়েবসাইটের লিংক (URL)",
        permissionCheckbox = "আমি এই ওয়েবসাইটটি নিরাপদ প্যাসিভ স্ক্যান করার অনুমতিপ্রাপ্ত",
        scanButton = "বাগ স্ক্যান করুন",
        scanningButton = "বাগ খোঁজা হচ্ছে...",
        damageSuffix = "ক্ষতি",
        aiSummaryTitle = "AI নিরাপত্তা বিশ্লেষণ",
        bugListTitle = "পাওয়া বাগ, কারণ ও সমাধান",
        sortedByDamage = "ক্ষতির % অনুসারে",
        whyHappenedLabel = "কেন এই বাগটি হয়েছে:",
        howToFixLabel = "কীভাবে সলভ করবেন (নির্দেশনা):",
        openDetailsLink = "পূর্ণ নির্দেশনা, CVSS 4.0 ও রিপোর্ট দেখুন →",
        emptyHealthy = "এই প্যাসিভ স্ক্যানে বড় কোনো হেডার দুর্বলতা মেলেনি!",
        howToUseTitle = "কিভাবে বাগ খুঁজবেন?",
        howToUseSteps = "১. উপরে ওয়েবসাইটের লিংক দিন (যেমন demo.owasp-juice.shop)\n২. অনুমতির ঘরে টিক দিন\n৩. 'বাগ স্ক্যান করুন' চাপলে প্রতিটি বাগ, কেন হয়েছে, কীভাবে সলভ করবেন ও কত % ক্ষতি হতে পারে তা দেখাবে।",
        securityTxtYes = "security.txt পাওয়া গেছে",
        securityTxtNo = "security.txt পাওয়া যায়নি",
        totalBugsFormat = { count, http, tls -> "মোট ${count}টি বাগ • HTTP $http • $tls" },
        riskVerdictFor = { pct ->
            when {
                pct >= 80 -> "অতি উচ্চ ঝুঁকি (Critical)"
                pct >= 60 -> "উচ্চ ঝুঁকি (High)"
                pct >= 35 -> "মাঝারি ঝুঁকি (Medium)"
                pct > 0 -> "কম ঝুঁকি (Low)"
                else -> "নিরাপদ (Healthy)"
            }
        },
        findingsHeader = "বাগ রিপোর্ট ও ক্ষতির তালিকা",
        findingsSubheader = "বাগ কেন হয়েছে, সমাধানের নির্দেশনা, CVSS 4.0 ও রিপোর্ট এক্সপোর্ট।",
        addFindingBtn = "যোগ করুন",
        allFilterLabel = "সবগুলো",
        emptyFindingsText = "এখনো কোনো বাগ রিপোর্ট নেই। 'বাগ স্ক্যান' ট্যাবে ওয়েবসাইট লিংক দিয়ে স্ক্যান করুন।",
        openWorkspaceBtn = "সমাধান, CVSS 4.0 ও রিপোর্ট এক্সপোর্ট",
        progTabMy = "আমার প্রোগ্রাম",
        progTabDiscover = "ডিসকভার",
        progTabParser = "পলিসি পার্সার",
        myProgramsTitle = "অনুমোদিত প্রোগ্রাম",
        myProgramsSub = "Paid Bounty, VDP এবং Safe Lab টার্গেট আলাদা করে সংরক্ষিত।",
        addProgramBtn = "যোগ",
        emptyProgramsText = "কোনো প্রোগ্রাম নেই। 'ডিসকভার' থেকে ইমপোর্ট করুন বা 'বাগ স্ক্যান' থেকে ওয়েবসাইট স্ক্যান করুন।",
        approvedActiveText = "অনুমোদিত (স্ক্যান সচল)",
        approvalOffText = "অনুমোদন বন্ধ",
        controlTabAi = "AI ও ভাষা",
        controlTabScope = "স্কোপ ও হিস্ট্রি",
        controlTabAudit = "লগ ও একাউন্ট",
        languageCardTitle = "অ্যাপের ভাষা নির্বাচন (App Language)",
        languageCardSub = "বাংলা, English বা Español বেছে নিন — পুরো অ্যাপ ও AI রিপোর্ট সাথে সাথে বদলে যাবে।",
        wsRootCauseTitle = "কেন এই বাগটি হয়েছে (Root Cause)",
        wsHowToFixTitle = "কীভাবে সলভ করবেন (ধাপে ধাপে নির্দেশনা)",
        wsPipelineTitle = "৭-ধাপের ভেরিফিকেশন পাইপলাইন",
        wsCrossReviewBtn = "ডুয়াল-AI ক্রস-রিভিউ চালান",
        wsCvssTitle = "CVSS 4.0 ক্যালকুলেটর",
        wsSaveCvssBtn = "CVSS 4.0 স্কোর সেভ করুন",
        wsQcTitle = "৯-পয়েন্ট কোয়ালিটি চেক গেট",
        wsQcAllPassed = "সবগুলো ৯টি কোয়ালিটি চেক পাস করেছে।",
        wsHumanApproved = "এক্সপোর্টের জন্য অনুমোদিত",
        wsRequireApproval = "মানুষের অনুমোদন প্রয়োজন",
        wsCopy = "কপি",
        wsShare = "শেয়ার",
        wsClose = "বন্ধ করুন"
    )

    AppLanguage.EN -> AppStrings(
        appName = "BountyScope",
        navScanner = "Bug Scan",
        navPrograms = "Programs",
        navFindings = "Reports",
        navControl = "AI & Settings",
        emergencyStop = "STOP",
        emergencyResume = "Resume",
        languageLabel = "Language",
        authTagline = "Find Website Security Bugs & Damage Risk Score",
        authSubtitle = "Paste a website URL to run an authorized passive scan, see why each bug happened, its 0%–100% risk score, and step-by-step fix instructions.",
        authBullet1Title = "1. Direct Website URL Scan",
        authBullet1Sub = "Runs scope-checked non-destructive passive security checks.",
        authBullet2Title = "2. Root Cause & Fix Guide",
        authBullet2Sub = "Explains why each bug happened and clear step-by-step instructions to fix it.",
        authBullet3Title = "3. Damage % Score & AI Report",
        authBullet3Sub = "Visualizes estimated impact percentage for every vulnerability.",
        signInWithGoogle = "Continue with Google",
        signOut = "Sign Out",
        scannerEyebrow = "WEBSITE BUG RADAR",
        scannerHeadline = "Scan Website Link for Bugs",
        urlInputLabel = "Website URL",
        permissionCheckbox = "I am authorized to run a safe passive scan on this website",
        scanButton = "Scan for Bugs",
        scanningButton = "Scanning Website...",
        damageSuffix = "Risk",
        aiSummaryTitle = "AI Security Analysis",
        bugListTitle = "Detected Bugs, Causes & Fix Guide",
        sortedByDamage = "Sorted by Risk %",
        whyHappenedLabel = "Why This Bug Happened:",
        howToFixLabel = "How to Solve It (Step-by-Step):",
        openDetailsLink = "Full Fix Guide, CVSS 4.0 & Report →",
        emptyHealthy = "No major passive header weaknesses found on this target!",
        howToUseTitle = "How to Scan a Website?",
        howToUseSteps = "1. Enter a website URL above (e.g. demo.owasp-juice.shop)\n2. Confirm permission checkbox\n3. Tap 'Scan for Bugs' to see each bug, its 0%–100% damage score, why it happened, and how to fix it.",
        securityTxtYes = "security.txt found",
        securityTxtNo = "security.txt missing",
        totalBugsFormat = { count, http, tls -> "$count bugs found • HTTP $http • $tls" },
        riskVerdictFor = { pct ->
            when {
                pct >= 80 -> "Critical Exposure"
                pct >= 60 -> "High Exposure"
                pct >= 35 -> "Medium Exposure"
                pct > 0 -> "Low Exposure"
                else -> "Healthy Baseline"
            }
        },
        findingsHeader = "Bug Reports & Risk Scores",
        findingsSubheader = "Root causes, step-by-step fixes, CVSS 4.0 scoring, and Markdown/HTML export.",
        addFindingBtn = "Add",
        allFilterLabel = "All",
        emptyFindingsText = "No bug reports yet. Scan a website URL in the Bug Scan tab or log one manually.",
        openWorkspaceBtn = "Fix Guide, CVSS 4.0 & Export",
        progTabMy = "My Programs",
        progTabDiscover = "Discover",
        progTabParser = "Policy Parser",
        myProgramsTitle = "Authorized Programs",
        myProgramsSub = "Separates Paid Bounty, VDP, and Safe Lab targets.",
        addProgramBtn = "Add",
        emptyProgramsText = "No programs yet. Import from Discover or scan an authorized site in Bug Scan.",
        approvedActiveText = "Approved (Active Ready)",
        approvalOffText = "Passive Only",
        controlTabAi = "AI & Language",
        controlTabScope = "Scope & History",
        controlTabAudit = "Audit & Account",
        languageCardTitle = "App Language",
        languageCardSub = "Switch instantly between বাংলা, English, and Español across the UI and AI summaries.",
        wsRootCauseTitle = "Why This Bug Happened (Root Cause)",
        wsHowToFixTitle = "How to Solve It (Step-by-Step Instructions)",
        wsPipelineTitle = "7-Stage Verification Pipeline",
        wsCrossReviewBtn = "Run Dual-AI Cross-Review",
        wsCvssTitle = "CVSS 4.0 Calculator",
        wsSaveCvssBtn = "Save CVSS 4.0 Score",
        wsQcTitle = "9-Point Quality Control Gate",
        wsQcAllPassed = "All 9 blocking QC checks passed.",
        wsHumanApproved = "Human Approved for Export",
        wsRequireApproval = "Require Human Approval",
        wsCopy = "Copy",
        wsShare = "Share",
        wsClose = "Close"
    )

    AppLanguage.ES -> AppStrings(
        appName = "BountyScope",
        navScanner = "Escáner",
        navPrograms = "Programas",
        navFindings = "Reportes",
        navControl = "IA y Ajustes",
        emergencyStop = "STOP",
        emergencyResume = "Reanudar",
        languageLabel = "Idioma",
        authTagline = "Detecta Fallos Web y Porcentaje de Riesgo",
        authSubtitle = "Ingresa la URL de un sitio web para ejecutar un escaneo pasivo autorizado, ver por qué ocurrió cada fallo, su % de daño y cómo solucionarlo paso a paso.",
        authBullet1Title = "1. Escaneo Directo por URL",
        authBullet1Sub = "Ejecuta verificaciones pasivas no destructivas dentro del alcance permitido.",
        authBullet2Title = "2. Causa Raíz y Guía de Solución",
        authBullet2Sub = "Explica por qué ocurrió cada vulnerabilidad e instrucciones claras para corregirla.",
        authBullet3Title = "3. Puntaje de Daño % e Informe IA",
        authBullet3Sub = "Visualiza el porcentaje estimado de riesgo para cada fallo.",
        signInWithGoogle = "Continuar con Google",
        signOut = "Cerrar sesión",
        scannerEyebrow = "RADAR DE FALLOS WEB",
        scannerHeadline = "Escanea una Web por Vulnerabilidades",
        urlInputLabel = "URL del Sitio Web",
        permissionCheckbox = "Tengo autorización para ejecutar un escaneo pasivo seguro en este sitio",
        scanButton = "Escanear Bugs",
        scanningButton = "Escaneando Sitio...",
        damageSuffix = "Daño",
        aiSummaryTitle = "Análisis de Seguridad IA",
        bugListTitle = "Fallos, Causas y Solución",
        sortedByDamage = "Ordenado por % de daño",
        whyHappenedLabel = "Por qué ocurrió este fallo:",
        howToFixLabel = "Cómo solucionarlo (Paso a paso):",
        openDetailsLink = "Guía completa, CVSS 4.0 y Reporte →",
        emptyHealthy = "¡No se detectaron debilidades pasivas graves en las cabeceras!",
        howToUseTitle = "¿Cómo escanear un sitio web?",
        howToUseSteps = "1. Ingresa la URL arriba (ej. demo.owasp-juice.shop)\n2. Marca la casilla de permiso\n3. Toca 'Escanear Bugs' para ver cada fallo, su % de daño, por qué ocurrió y cómo resolverlo.",
        securityTxtYes = "security.txt encontrado",
        securityTxtNo = "security.txt ausente",
        totalBugsFormat = { count, http, tls -> "$count fallos • HTTP $http • $tls" },
        riskVerdictFor = { pct ->
            when {
                pct >= 80 -> "Riesgo Crítico"
                pct >= 60 -> "Riesgo Alto"
                pct >= 35 -> "Riesgo Medio"
                pct > 0 -> "Riesgo Bajo"
                else -> "Configuración Segura"
            }
        },
        findingsHeader = "Reportes de Fallos y Riesgo",
        findingsSubheader = "Causas raíz, pasos de corrección, CVSS 4.0 y exportación Markdown/HTML.",
        addFindingBtn = "Agregar",
        allFilterLabel = "Todos",
        emptyFindingsText = "Aún no hay reportes. Escanea una URL en la pestaña Escáner.",
        openWorkspaceBtn = "Solución, CVSS 4.0 y Exportar",
        progTabMy = "Mis Programas",
        progTabDiscover = "Descubrir",
        progTabParser = "Analizador",
        myProgramsTitle = "Programas Autorizados",
        myProgramsSub = "Separa programas de recompensa, VDP y Safe Lab.",
        addProgramBtn = "Agregar",
        emptyProgramsText = "No hay programas aún. Importa desde Descubrir o escanea un sitio.",
        approvedActiveText = "Aprobado (Listo)",
        approvalOffText = "Solo Pasivo",
        controlTabAi = "IA e Idioma",
        controlTabScope = "Alcance e Historial",
        controlTabAudit = "Auditoría y Cuenta",
        languageCardTitle = "Idioma de la Aplicación",
        languageCardSub = "Cambia al instante entre বাংলা, English y Español en toda la app y los análisis de IA.",
        wsRootCauseTitle = "Por qué ocurrió este fallo (Causa Raíz)",
        wsHowToFixTitle = "Cómo solucionarlo (Instrucciones paso a paso)",
        wsPipelineTitle = "Pipeline de Verificación en 7 Etapas",
        wsCrossReviewBtn = "Ejecutar Revisión Cruzada IA",
        wsCvssTitle = "Calculadora CVSS 4.0",
        wsSaveCvssBtn = "Guardar Puntaje CVSS 4.0",
        wsQcTitle = "Control de Calidad de 9 Puntos",
        wsQcAllPassed = "Pasó las 9 verificaciones de calidad.",
        wsHumanApproved = "Aprobado para Exportar",
        wsRequireApproval = "Requiere Aprobación Humana",
        wsCopy = "Copiar",
        wsShare = "Compartir",
        wsClose = "Cerrar"
    )
}

data class BugExplanation(
    val localizedTitle: String,
    val whyItHappened: String,
    val howToFixSteps: String
)

object BugExplanationResolver {

    fun resolve(finding: VulnerabilityFinding, language: AppLanguage): BugExplanation {
        val text = "${finding.title} ${finding.category} ${finding.summary}".lowercase()

        return when {
            text.contains("cors") || text.contains("access-control-allow") -> corsExplanation(language)
            text.contains("content-security-policy") || text.contains("csp") -> cspExplanation(language)
            text.contains("clickjack") || text.contains("x-frame-options") || text.contains("frame") -> clickjackingExplanation(language)
            text.contains("cookie") || text.contains("httponly") || text.contains("samesite") -> cookieExplanation(language)
            text.contains("hsts") || text.contains("strict-transport-security") -> hstsExplanation(language)
            text.contains("x-content-type-options") || text.contains("nosniff") -> nosniffExplanation(language)
            text.contains("server") || text.contains("x-powered-by") || text.contains("version disclosure") -> serverBannerExplanation(language)
            text.contains("robots.txt") -> robotsExplanation(language)
            text.contains("idor") || text.contains("bola") || text.contains("access control") -> accessControlExplanation(language, finding)
            text.contains("xss") || text.contains("cross-site scripting") -> xssExplanation(language, finding)
            text.contains("sql") -> sqliExplanation(language, finding)
            else -> genericExplanation(language, finding)
        }
    }

    private fun corsExplanation(lang: AppLanguage) = when (lang) {
        AppLanguage.BN -> BugExplanation(
            localizedTitle = "অনুমতিহীন CORS নীতি ও ক্রেডেনশিয়াল ঝুঁকি",
            whyItHappened = "সার্ভারের CORS কনফিগারেশনে সব ডোমেইন ('*') বা যেকোনো অরিজিনকে অনুমোদন দেওয়া হয়েছে এবং একইসাথে Access-Control-Allow-Credentials: true চালু রাখা হয়েছে। ফলে অপরিচিত ক্ষতিকর ওয়েবসাইটও ইউজারের ব্রাউজার সেশন ব্যবহার করে API ডাটা পড়ার চেষ্টা করতে পারে।",
            howToFixSteps = "১. Access-Control-Allow-Origin থেকে '*' বাদ দিন।\n২. আপনার নিজের বিশ্বস্ত ডোমেইনের একটি নির্দিষ্ট Allowlist (যেমন: https://app.yoursite.com) তৈরি করে সার্ভার কোডে যাচাই করুন।\n৩. পাবলিক ডাটা ছাড়া প্রাইভেট API-তে Access-Control-Allow-Credentials: true বন্ধ রাখুন।\n৪. ব্রাউজারে 'Vary: Origin' হেডার যোগ করে ক্যাশ পয়জনিং প্রতিরোধ করুন।"
        )
        AppLanguage.EN -> BugExplanation(
            localizedTitle = "Permissive CORS Policy with Credentials",
            whyItHappened = "The server configured Access-Control-Allow-Origin with '*' (or reflected arbitrary Origin headers) alongside Access-Control-Allow-Credentials: true, allowing untrusted third-party sites to attempt authenticated cross-origin API reads.",
            howToFixSteps = "1. Replace wildcard '*' with a strict server-side allowlist of trusted origins.\n2. Validate the incoming Origin header exactly against the allowlist before echoing it.\n3. Disable Access-Control-Allow-Credentials: true on endpoints that do not require cross-origin cookies.\n4. Always return 'Vary: Origin' so proxies do not cache cross-origin headers improperly."
        )
        AppLanguage.ES -> BugExplanation(
            localizedTitle = "Política CORS Permisiva con Credenciales",
            whyItHappened = "El servidor devolvió Access-Control-Allow-Origin: * junto con Access-Control-Allow-Credentials: true, lo que permite que sitios externos maliciosos intenten leer datos autenticados desde el navegador de la víctima.",
            howToFixSteps = "1. Elimina el comodín '*' en Access-Control-Allow-Origin.\n2. Crea una lista blanca estricta de dominios de confianza en el backend.\n3. Desactiva Access-Control-Allow-Credentials: true en rutas públicas.\n4. Agrega la cabecera 'Vary: Origin' en todas las respuestas CORS."
        )
    }

    private fun cspExplanation(lang: AppLanguage) = when (lang) {
        AppLanguage.BN -> BugExplanation(
            localizedTitle = "Content-Security-Policy (CSP) হেডার অনুপস্থিত",
            whyItHappened = "ওয়েব সার্ভার বা রিভার্স প্রক্সি থেকে ব্রাউজারে কোনো Content-Security-Policy হেডার পাঠানো হয়নি। ফলে ব্রাউজার বুঝতে পারে না কোন জাভাস্ক্রিপ্ট বা রিসোর্স নিরাপদ—কোনো XSS বাগ থাকলে আক্রমণকারী সহজেই ক্ষতিকর স্ক্রিপ্ট চালাতে পারবে।",
            howToFixSteps = "১. সার্ভার/Nginx-এ 'Content-Security-Policy' রেসপন্স হেডার যোগ করুন।\n২. শুরুতে রিপোর্ট মোডে টেস্ট করুন: default-src 'self'; object-src 'none'; base-uri 'self';\n৩. সব ইনলাইন স্ক্রিপ্ট সরিয়ে 'nonce' বা 'hash' ভিত্তিক script-src চালু করুন (unsafe-inline ব্যবহার করবেন না)।\n৪. ফ্রেম সুরক্ষার জন্য frame-ancestors 'self' যোগ করুন।"
        )
        AppLanguage.EN -> BugExplanation(
            localizedTitle = "Missing Content-Security-Policy (CSP)",
            whyItHappened = "The web server or reverse proxy omitted the Content-Security-Policy response header, leaving browsers without rules on which scripts, styles, or frames are allowed to execute.",
            howToFixSteps = "1. Add a Content-Security-Policy header at your reverse proxy or web framework.\n2. Start with: default-src 'self'; object-src 'none'; base-uri 'self'; frame-ancestors 'self';\n3. Replace inline <script> blocks with cryptographic nonces or hashes instead of 'unsafe-inline'.\n4. Monitor violations with Content-Security-Policy-Report-Only before enforcing."
        )
        AppLanguage.ES -> BugExplanation(
            localizedTitle = "Falta la cabecera Content-Security-Policy (CSP)",
            whyItHappened = "El servidor no envió la cabecera Content-Security-Policy, dejando al navegador sin restricciones sobre qué scripts externos o en línea pueden ejecutarse si existe un fallo XSS.",
            howToFixSteps = "1. Configura la cabecera Content-Security-Policy en tu servidor o proxy inverso.\n2. Usa una base segura: default-src 'self'; object-src 'none'; base-uri 'self'; frame-ancestors 'self';\n3. Usa nonces o hashes para scripts en lugar de 'unsafe-inline'.\n4. Prueba primero con Content-Security-Policy-Report-Only."
        )
    }

    private fun clickjackingExplanation(lang: AppLanguage) = when (lang) {
        AppLanguage.BN -> BugExplanation(
            localizedTitle = "ক্লিকজ্যাকিং ঝুঁকি (Frame Protection নেই)",
            whyItHappened = "সার্ভার রেসপন্সে 'X-Frame-Options' বা CSP 'frame-ancestors' সেট করা হয়নি। এই কারণে যেকোনো বাইরের ওয়েবসাইট আপনার পেজটি গোপন <iframe>-এর ভেতর লোড করে ইউজারকে দিয়ে অজান্তেই বাটনে ক্লিক করাতে পারে।",
            howToFixSteps = "১. Nginx বা Apache কনফিগে যোগ করুন: add_header X-Frame-Options \"DENY\" always;\n২. আধুনিক ব্রাউজারের জন্য CSP-তে যোগ করুন: frame-ancestors 'none'; (অথবা নিজের সাইটের জন্য 'self')।\n৩. লগইন, পেমেন্ট বা অ্যাকাউন্ট সেটিংস পেজে এটি বাধ্যতামূলকভাবে চালু করুন।"
        )
        AppLanguage.EN -> BugExplanation(
            localizedTitle = "Clickjacking Exposure (Missing Frame Protection)",
            whyItHappened = "Neither X-Frame-Options nor CSP frame-ancestors was returned by the server, allowing malicious sites to embed this page inside a transparent <iframe> and trick users into unintended clicks.",
            howToFixSteps = "1. Add CSP directive: Content-Security-Policy: frame-ancestors 'none'; (or 'self').\n2. Add legacy fallback header: X-Frame-Options: DENY (or SAMEORIGIN).\n3. Verify all sensitive action pages (login, transfer, settings) return both headers."
        )
        AppLanguage.ES -> BugExplanation(
            localizedTitle = "Exposición a Clickjacking (Sin protección de marcos)",
            whyItHappened = "El servidor no incluye X-Frame-Options ni frame-ancestors en CSP, permitiendo que una web externa cargue esta página dentro de un <iframe> oculto para engañar al usuario.",
            howToFixSteps = "1. Añade a tu CSP: frame-ancestors 'none'; (o 'self' si usas marcos propios).\n2. Agrega la cabecera de respaldo: X-Frame-Options: DENY.\n3. Verifica las rutas críticas como login, pagos y ajustes de cuenta."
        )
    }

    private fun cookieExplanation(lang: AppLanguage) = when (lang) {
        AppLanguage.BN -> BugExplanation(
            localizedTitle = "সেশন কুকিতে Secure / HttpOnly ফ্ল্যাগ অনুপস্থিত",
            whyItHappened = "ব্যাকএন্ড অ্যাপ্লিকেশন Set-Cookie পাঠানোর সময় 'Secure' বা 'HttpOnly' অ্যাট্রিবিউট যোগ করেনি। 'HttpOnly' না থাকলে জাভাস্ক্রিপ্ট দিয়ে সেশন কুকি চুরি হতে পারে এবং 'Secure' না থাকলে অনিরাপদ HTTP কানেকশনেও কুকি ফাঁস হতে পারে।",
            howToFixSteps = "১. সার্ভার সেশন/অথেনটিকেশন কোডে কুকি অপশনে `httpOnly: true` এবং `secure: true` সেট করুন।\n২. CSRF হামলা ঠেকাতে `sameSite: 'Lax'` বা `'Strict'` যোগ করুন।\n৩. প্রোডাকশনে ব্রাউজার DevTools > Application > Cookies ট্যাবে গিয়ে নিশ্চিত করুন প্রতিটি সেশন কুকিতে তিনটি চিহ্নই আছে।"
        )
        AppLanguage.EN -> BugExplanation(
            localizedTitle = "Cookie Missing Secure or HttpOnly Flag",
            whyItHappened = "The backend emitted a Set-Cookie header without HttpOnly or Secure flags. Without HttpOnly, client-side JavaScript (XSS) can read the cookie; without Secure, it could be sent over plaintext HTTP.",
            howToFixSteps = "1. Update your auth/session cookie configuration to set `HttpOnly` and `Secure` flags.\n2. Add `SameSite=Lax` (or `SameSite=Strict` for sensitive flows) to block CSRF.\n3. Confirm in browser DevTools > Application > Cookies that every session token has Secure, HttpOnly, and SameSite set."
        )
        AppLanguage.ES -> BugExplanation(
            localizedTitle = "Cookie sin banderas Secure o HttpOnly",
            whyItHappened = "El backend envió una cabecera Set-Cookie sin HttpOnly o Secure. Sin HttpOnly, JavaScript puede leer la cookie ante un XSS; sin Secure, puede viajar sin cifrar por HTTP.",
            howToFixSteps = "1. Configura `httpOnly: true` y `secure: true` al crear cookies de sesión en el backend.\n2. Añade `SameSite=Lax` o `Strict` para proteger contra CSRF.\n3. Verifica en DevTools > Application > Cookies que todas las sesiones tengan estos atributos."
        )
    }

    private fun hstsExplanation(lang: AppLanguage) = when (lang) {
        AppLanguage.BN -> BugExplanation(
            localizedTitle = "HSTS (Strict-Transport-Security) হেডার অনুপস্থিত",
            whyItHappened = "সাইটটি HTTPS-এ চললেও সার্ভার 'Strict-Transport-Security' হেডার দেয়নি। ফলে কেউ প্রথমবার http:// লিখলে বা পাবলিক Wi-Fi ব্যবহার করলে মাঝপথে SSL-Stripping হামলার ঝুঁকি থেকে যায়।",
            howToFixSteps = "১. শুধু HTTPS রেসপন্সে এই হেডার যোগ করুন:\nStrict-Transport-Security: max-age=31536000; includeSubDomains\n২. সব সাবডোমেইন HTTPS সাপোর্ট নিশ্চিত হলে `; preload` যোগ করতে পারেন।\n৩. HTTP (পোর্ট ৮০) থেকে সব ট্রাফিক ৩০১ রিডাইরেক্ট করে HTTPS-এ পাঠান।"
        )
        AppLanguage.EN -> BugExplanation(
            localizedTitle = "Missing Strict-Transport-Security (HSTS)",
            whyItHappened = "Although served over HTTPS, the server did not return a Strict-Transport-Security header, leaving first-visit HTTP connections vulnerable to SSL-stripping downgrade attacks.",
            howToFixSteps = "1. Add to HTTPS responses: Strict-Transport-Security: max-age=31536000; includeSubDomains\n2. Ensure all HTTP (port 80) traffic permanently redirects (301) to HTTPS.\n3. Optionally register on hstspreload.org after verifying all subdomains support HTTPS."
        )
        AppLanguage.ES -> BugExplanation(
            localizedTitle = "Falta cabecera Strict-Transport-Security (HSTS)",
            whyItHappened = "Aunque el sitio usa HTTPS, no envía la cabecera HSTS, permitiendo posibles ataques de degradación (SSL stripping) en redes Wi-Fi inseguras.",
            howToFixSteps = "1. Agrega en respuestas HTTPS: Strict-Transport-Security: max-age=31536000; includeSubDomains\n2. Redirige todo el tráfico HTTP (puerto 80) a HTTPS con código 301.\n3. Verifica que todos los subdominios funcionen bajo HTTPS."
        )
    }

    private fun nosniffExplanation(lang: AppLanguage) = when (lang) {
        AppLanguage.BN -> BugExplanation(
            localizedTitle = "X-Content-Type-Options: nosniff হেডার নেই",
            whyItHappened = "সার্ভার 'X-Content-Type-Options: nosniff' হেডার না পাঠানোয় ব্রাউজার ফাইলের ধরন (MIME Type) অনুমান করার চেষ্টা করে। ইউজারের আপলোড করা সাধারণ টেক্সট বা ছবিকেও ব্রাউজার ভুল করে স্ক্রিপ্ট হিসেবে চালাতে পারে।",
            howToFixSteps = "১. সার্ভার বা CDN কনফিগারেশনে সব রেসপন্সে যোগ করুন:\nX-Content-Type-Options: nosniff\n২. প্রতিটি ফাইলের জন্য সঠিক Content-Type (যেমন application/json, image/png) পাঠান।"
        )
        AppLanguage.EN -> BugExplanation(
            localizedTitle = "Missing X-Content-Type-Options: nosniff",
            whyItHappened = "The response omitted X-Content-Type-Options: nosniff, allowing browsers to perform MIME-type sniffing and potentially treat uploaded or dynamic files as executable scripts.",
            howToFixSteps = "1. Configure your server/CDN to send `X-Content-Type-Options: nosniff` on every response.\n2. Always pair it with explicit, accurate `Content-Type` headers (e.g., `application/json`)."
        )
        AppLanguage.ES -> BugExplanation(
            localizedTitle = "Falta cabecera X-Content-Type-Options: nosniff",
            whyItHappened = "El servidor no incluyó X-Content-Type-Options: nosniff, lo que permite que el navegador adivine el tipo MIME y ejecute archivos subidos como scripts.",
            howToFixSteps = "1. Configura tu servidor o CDN para devolver `X-Content-Type-Options: nosniff` en todas las respuestas.\n2. Envía siempre el encabezado `Content-Type` exacto."
        )
    }

    private fun serverBannerExplanation(lang: AppLanguage) = when (lang) {
        AppLanguage.BN -> BugExplanation(
            localizedTitle = "সার্ভার ও ফ্রেমওয়ার্কের ভার্সন তথ্য ফাঁস",
            whyItHappened = "ডিফল্ট সার্ভার কনফিগারেশন চালু থাকায় `Server` বা `X-Powered-By` হেডারে আপনার সার্ভারের নাম ও নির্দিষ্ট ভার্সন (যেমন nginx/1.18 বা Express) দেখা যাচ্ছে। হ্যাকাররা এই ভার্সনের পরিচিত CVE বাগ খুঁজে বের করতে পারে।",
            howToFixSteps = "১. Nginx হলে nginx.conf-এ `server_tokens off;` যোগ করুন।\n২. Apache হলে `ServerTokens Prod` এবং `ServerSignature Off` সেট করুন।\n৩. Express.js হলে `app.disable('x-powered-by')` লিখুন।\n৪. রিভার্স প্রক্সি বা Cloudflare-এ X-Powered-By হেডার মুছে দিন।"
        )
        AppLanguage.EN -> BugExplanation(
            localizedTitle = "Server & Framework Version Disclosure",
            whyItHappened = "Default web server or framework settings leave exact software names and version numbers in `Server` or `X-Powered-By` headers, helping attackers match known CVEs.",
            howToFixSteps = "1. Nginx: set `server_tokens off;` inside `http {}`.\n2. Apache: set `ServerTokens Prod` and `ServerSignature Off`.\n3. Express.js / PHP: use `app.disable('x-powered-by')` or `expose_php = Off`.\n4. Strip `X-Powered-By` at your reverse proxy or WAF."
        )
        AppLanguage.ES -> BugExplanation(
            localizedTitle = "Divulgación de Versión de Servidor y Framework",
            whyItHappened = "La configuración por defecto expone el nombre y la versión exacta del software en las cabeceras `Server` o `X-Powered-By`, facilitando buscar vulnerabilidades conocidas (CVE).",
            howToFixSteps = "1. Nginx: añade `server_tokens off;`.\n2. Apache: usa `ServerTokens Prod` y `ServerSignature Off`.\n3. Express/PHP: usa `app.disable('x-powered-by')` o `expose_php = Off`."
        )
    }

    private fun robotsExplanation(lang: AppLanguage) = when (lang) {
        AppLanguage.BN -> BugExplanation(
            localizedTitle = "robots.txt-তে সংবেদনশীল পাথ বা অ্যাডমিন লিংক প্রকাশ",
            whyItHappened = "সার্চ ইঞ্জিনকে ব্লক করার জন্য ডেভেলপার `robots.txt` ফাইলে `/admin`, `/backup`, বা প্রাইভেট `/api` পাথের নাম লিখে রেখেছেন। এটি সবার জন্য উন্মুক্ত থাকায় আক্রমণকারীরা সরাসরি গোপন পেজের ঠিকানা পেয়ে যায়।",
            howToFixSteps = "১. মনে রাখবেন robots.txt কোনো নিরাপত্তা ব্যবস্থা নয়—অ্যাডমিন ও ব্যাকআপ পেজে শক্তিশালী অথেনটিকেশন (Auth + Role Check) বসান।\n২. গোপন বা অভ্যন্তরীণ রাউটের নাম robots.txt থেকে সরিয়ে ফেলুন।\n৩. সংবেদনশীল পাথে সার্ভার থেকে HTTP `401/403` বা VPN/IP রেস্ট্রিকশন ব্যবহার করুন।"
        )
        AppLanguage.EN -> BugExplanation(
            localizedTitle = "Sensitive Paths Disclosed in robots.txt",
            whyItHappened = "Internal endpoints (such as admin, backup, or internal API paths) were listed under Disallow in public `robots.txt`, unintentionally giving attackers a map of sensitive routes.",
            howToFixSteps = "1. Enforce strict server-side authentication and RBAC on all sensitive routes—never rely on robots.txt for security.\n2. Remove sensitive internal/admin path hints from `robots.txt`.\n3. Restrict internal dashboards by VPN or IP allowlist."
        )
        AppLanguage.ES -> BugExplanation(
            localizedTitle = "Rutas Sensibles Expuestas en robots.txt",
            whyItHappened = "Se listaron rutas internas (/admin, /backup, /api) en el archivo público `robots.txt`, revelando directamente posibles objetivos a atacantes.",
            howToFixSteps = "1. Protege siempre esas rutas con autenticación fuerte y control de acceso en el servidor.\n2. Elimina las rutas privadas del archivo `robots.txt`.\n3. Limita paneles internos mediante VPN o lista blanca de IPs."
        )
    }

    private fun accessControlExplanation(lang: AppLanguage, finding: VulnerabilityFinding) = when (lang) {
        AppLanguage.BN -> BugExplanation(
            localizedTitle = finding.title,
            whyItHappened = "সার্ভার শুধুমাত্র ইউজার লগইন আছে কিনা তা যাচাই করেছে, কিন্তু ওই নির্দিষ্ট ডাটা বা আইডির (ID) আসল মালিক কে তা সার্ভার-সাইডে যাচাই করেনি (IDOR / Broken Access Control)।",
            howToFixSteps = "১. প্রতিটি API এন্ডপয়েন্টে ডাটা দেওয়ার আগে যাচাই করুন `record.ownerId == authenticatedUser.id`।\n২. অনুমানযোগ্য ক্রমিক আইডি (১, ২, ৩) বদলে UUID ব্যবহার করুন।\n৩. অবজেক্ট-লেভেল অথরাইজেশন ইউনিট টেস্ট যোগ করুন।"
        )
        AppLanguage.EN -> BugExplanation(
            localizedTitle = finding.title,
            whyItHappened = finding.preconditions.ifBlank { "The endpoint checks authentication but fails to verify server-side ownership or role permission for the requested resource ID." },
            howToFixSteps = finding.remediation.ifBlank { "1. Enforce strict object-level authorization (`resource.ownerId == currentUser.id`) on every API call.\n2. Never trust client-supplied user IDs or roles.\n3. Add automated integration tests for cross-user access denial (HTTP 403)." }
        )
        AppLanguage.ES -> BugExplanation(
            localizedTitle = finding.title,
            whyItHappened = "El servidor verifica si el usuario inició sesión, pero no comprueba si realmente es dueño del recurso solicitado (IDOR / Control de acceso roto).",
            howToFixSteps = "1. Verifica en el backend que `recurso.ownerId == usuarioAutenticado.id`.\n2. Usa identificadores UUID no predecibles.\n3. Añade pruebas automatizadas que validen respuestas 403 Forbidden."
        )
    }

    private fun xssExplanation(lang: AppLanguage, finding: VulnerabilityFinding) = when (lang) {
        AppLanguage.BN -> BugExplanation(
            localizedTitle = finding.title,
            whyItHappened = "ইউজারের দেওয়া ইনপুট কোনো এস্কেপিং বা স্যানিটাইজেশন ছাড়াই সরাসরি HTML বা DOM-এ রেন্ডার করা হয়েছে, ফলে স্ক্রিপ্ট ট্যাগ কার্যকর হয়ে যায়।",
            howToFixSteps = "১. সব আনট্রাস্টেড ইনপুট কনটেক্সট অনুযায়ী HTML-encode করুন।\n২. `innerHTML` বা `dangerouslySetInnerHTML` পরিহার করে `textContent` ব্যবহার করুন।\n৩. শক্তিশালী Content-Security-Policy (CSP) চালু করুন।"
        )
        AppLanguage.EN -> BugExplanation(
            localizedTitle = finding.title,
            whyItHappened = "Untrusted user input was rendered into HTML or DOM without contextual output encoding or sanitization.",
            howToFixSteps = "1. Apply context-aware output encoding for HTML, attributes, and JS.\n2. Replace `innerHTML` with safe text APIs (`textContent`).\n3. Enforce a strict CSP without `'unsafe-inline'`."
        )
        AppLanguage.ES -> BugExplanation(
            localizedTitle = finding.title,
            whyItHappened = "La entrada del usuario se insertó en el HTML o DOM sin codificación ni saneamiento adecuado.",
            howToFixSteps = "1. Codifica toda salida según el contexto HTML/atributo/JS.\n2. Evita `innerHTML` y usa `textContent`.\n3. Aplica una política CSP estricta sin `'unsafe-inline'`."
        )
    }

    private fun sqliExplanation(lang: AppLanguage, finding: VulnerabilityFinding) = when (lang) {
        AppLanguage.BN -> BugExplanation(
            localizedTitle = finding.title,
            whyItHappened = "ইউজারের ইনপুট সরাসরি SQL কোয়েরি স্ট্রিংয়ের সাথে জোড়া দেওয়া (String Concatenation) হয়েছে, ফলে ইনপুট কোয়েরির গঠন পরিবর্তন করতে পারে।",
            howToFixSteps = "১. সব ডাটাবেস কোয়েরিতে Parameterized Queries / Prepared Statements ব্যবহার করুন।\n২. ORM ব্যবহার করলে কাঁচা (Raw) স্ট্রিং কোয়েরি পরিহার করুন।\n৩. ইনপুট টাইপ ও দৈর্ঘ্য কঠোরভাবে যাচাই করুন।"
        )
        AppLanguage.EN -> BugExplanation(
            localizedTitle = finding.title,
            whyItHappened = "User input was concatenated directly into a raw SQL query string instead of binding parameters safely.",
            howToFixSteps = "1. Rewrite all queries using Parameterized Queries / Prepared Statements.\n2. Avoid raw SQL string interpolation in ORMs.\n3. Enforce strict input type validation and least-privilege DB accounts."
        )
        AppLanguage.ES -> BugExplanation(
            localizedTitle = finding.title,
            whyItHappened = "La entrada del usuario se concatenó directamente en una consulta SQL sin usar parámetros seguros.",
            howToFixSteps = "1. Usa consultas parametrizadas (Prepared Statements) en todo el backend.\n2. Evita concatenar cadenas en consultas ORM.\n3. Aplica principio de mínimo privilegio en la base de datos."
        )
    }

    private fun genericExplanation(lang: AppLanguage, finding: VulnerabilityFinding): BugExplanation {
        val why = when (lang) {
            AppLanguage.BN -> finding.preconditions.ifBlank {
                "সার্ভার বা অ্যাপ্লিকেশন কনফিগারেশনে নিরাপদ ডিফল্ট না থাকায় এই দুর্বলতাটি তৈরি হয়েছে: ${finding.actualResult.ifBlank { finding.summary }}"
            }
            AppLanguage.EN -> finding.preconditions.ifBlank { finding.summary.ifBlank { finding.actualResult } }
            AppLanguage.ES -> finding.preconditions.ifBlank {
                "Configuración insegura detectada en el servidor o aplicación: ${finding.actualResult.ifBlank { finding.summary }}"
            }
        }
        val fix = when (lang) {
            AppLanguage.BN -> finding.remediation.ifBlank {
                "১. সার্ভার কনফিগারেশন নিরাপদ ডিফল্টে আপডেট করুন।\n২. পরিবর্তন শেষে পুনরায় স্ক্যান করে যাচাই করুন।"
            }
            AppLanguage.EN -> finding.remediation.ifBlank {
                "1. Apply security hardening configuration.\n2. Re-scan the endpoint to confirm remediation."
            }
            AppLanguage.ES -> finding.remediation.ifBlank {
                "1. Aplica la configuración de endurecimiento recomendada.\n2. Vuelve a escanear para confirmar la corrección."
            }
        }
        return BugExplanation(
            localizedTitle = finding.title,
            whyItHappened = why,
            howToFixSteps = fix
        )
    }
}
