package com.fundcircle.app.architecture

import com.fundcircle.app.presentation.common.BaseViewModel
import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.declaration.KoFileDeclaration
import com.lemonappdev.konsist.api.ext.list.withNameEndingWith
import com.lemonappdev.konsist.api.verify.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The layer and naming rules of AGENTS.md (sections 2 and 5), as tests.
 *
 * Some rules start with an allow-list of the files that break them today; each entry names its
 * audit item (docs/audits/2026-12-06-agentic-readiness-audit.md). An allow-list may only shrink:
 * a new file that breaks the rule fails the test, and so does an entry whose file has been fixed,
 * so the list always says exactly what is left to do. Paths are relative to com/fundcircle/app/,
 * whichever module the file is in.
 *
 * The rules cover the production code of both modules, :app and :domain (ADR 0008). The compiler
 * now enforces the domain's layer rule (:domain has no Android or Firebase on its classpath); the
 * test stays as the readable statement of it.
 */
class ArchitectureTest {

    private val production = Konsist.scopeFromProduction(moduleName = "app") +
        Konsist.scopeFromProduction(moduleName = "domain")
    private val files = production.files

    @Test
    fun domainIsPureKotlin() = assertViolatorsAre(
        rule = "domain imports nothing from android, androidx, Google/Firebase, data or presentation",
        violators = files.inLayer("domain").filter { file ->
            file.imports.any { import ->
                import.name.startsWith("android.") ||
                    import.name.startsWith("androidx.") ||
                    import.name.startsWith("com.google.") ||
                    import.name.startsWith("$APP.data.") ||
                    import.name.startsWith("$APP.presentation.")
            }
        },
        allowed = emptySet(),
    )

    @Test
    fun theScopesSeeBothModules() {
        // Guards every other rule here: an empty scope would pass them all without checking anything.
        val paths = files.map { it.path.relative() }
        assertTrue("the :domain production scope", "domain/usecase/RecordDepositUseCase.kt" in paths)
        assertTrue("the :app production scope", "presentation/common/BaseViewModel.kt" in paths)
        val testPaths = (Konsist.scopeFromTest(moduleName = "app") + Konsist.scopeFromTest(moduleName = "domain"))
            .files.map { it.path.relative() }
        assertTrue("the :domain test scope", "domain/usecase/RecordDepositUseCaseTest.kt" in testPaths)
        assertTrue("the :app test scope", "architecture/ArchitectureTest.kt" in testPaths)
    }

    @Test
    fun domainLivesInTheDomainModule() {
        val appDomainFiles = Konsist.scopeFromProduction(moduleName = "app").files
            .filter { it.path.relative().startsWith("domain/") }
            .map { "app: ${it.path.relative()}" }
        val domainModuleOutsiders = Konsist.scopeFromProduction(moduleName = "domain").files
            .map { it.path.relative() }
            .filter { !it.startsWith("domain/") && it !in DOMAIN_MODULE_CORE_TYPES }
            .map { "domain: $it" }
        assertEquals(
            "The domain layer lives in the :domain module (domain/src/main/kotlin), and that module holds " +
                "nothing else but the pure-Kotlin core types the use cases need: $DOMAIN_MODULE_CORE_TYPES",
            emptyList<String>(),
            appDomainFiles + domainModuleOutsiders,
        )
    }

    @Test
    fun presentationNeverImportsData() = assertViolatorsAre(
        rule = "presentation imports domain and core, never data",
        violators = files.inLayer("presentation").filter { file ->
            file.imports.any { it.name.startsWith("$APP.data.") }
        },
        allowed = emptySet(),
    )

    @Test
    fun presentationWritesCircleDataOnlyThroughUseCases() = assertViolatorsAre(
        rule = "presentation never depends on the repositories that write circle data " +
            "(Fund, Member, Transaction, Account); call a use case",
        violators = files.inLayer("presentation").filter { file ->
            file.imports.any { it.name in CIRCLE_WRITE_REPOSITORIES }
        },
        allowed = emptySet(),
    )

    @Test
    fun dataAndCoreNeverImportPresentation() = assertViolatorsAre(
        rule = "data and core never import presentation",
        violators = (files.inLayer("data") + files.inLayer("core")).filter { file ->
            file.imports.any { it.name.startsWith("$APP.presentation.") }
        },
        allowed = emptySet(),
    )

    @Test
    fun firestoreNamesComeFromTheSchema() = assertViolatorsAre(
        rule = "collection and field names come from data/datasource/remote/FirestoreSchema.kt, never string literals",
        violators = files.inLayer("data")
            .filter { it.name != "FirestoreSchema" }
            .filter { file -> FIRESTORE_NAME_LITERAL.containsMatchIn(file.text) },
        allowed = emptySet(),
    )

    @Test
    fun snapshotListenersGoThroughTheSharedHelpers() = assertViolatorsAre(
        rule = "turn a Firestore listener into a Flow with observeList / observeDocument (FirestoreListeners.kt)",
        violators = files.inLayer("data")
            .filter { it.name != "FirestoreListeners" }
            .filter { it.text.contains("addSnapshotListener") },
        allowed = emptySet(),
    )

    @Test
    fun oneFirebaseErrorMapping() = assertViolatorsAre(
        rule = "map Firebase failures with data/repository/DomainErrors.kt toDomainError(), not a local copy",
        violators = files.inLayer("data")
            .filter { it.name != "DomainErrors" }
            .filter { it.text.contains("FirebaseFirestoreException.Code.") },
        allowed = emptySet(),
    )

    @Test
    fun aMemberIdSaysWhichIdItIs() = assertViolatorsAre(
        rule = "name a member's ID memberDocId (the document ID) or memberCode (the \"FC-001\" display code), " +
            "never memberId; only the DTOs keep the Firestore field name",
        violators = files
            .filter { !it.path.relative().startsWith("data/dto/") }
            .filter { file -> AMBIGUOUS_MEMBER_ID.containsMatchIn(file.text) },
        allowed = emptySet(),
    )

    @Test
    fun useCasesFailWithAFundCircleError() = assertViolatorsAre(
        rule = "a use case fails with Result.failure(FundCircleError...) (AGENTS.md section 5), never a raw " +
            "IllegalStateException or IllegalArgumentException, checkNotNull, requireNotNull or error()",
        violators = files
            .filter { it.path.relative().startsWith("domain/usecase/") }
            .filter { file -> RAW_FAILURE.containsMatchIn(file.text) },
        allowed = emptySet(),
    )

    @Test
    fun aReversalIsCalledAReversal() = assertViolatorsAre(
        rule = "call a reversal a reversal in Kotlin (ReverseEntryUseCase, Reversal, isReversed, reversalReason, " +
            "reversedAt, reversedBy); only the DTOs and FirestoreSchema keep the Firestore names isVoid, voidReason, voidedAt and voidedBy",
        violators = files
            .filter { !it.path.relative().startsWith("data/dto/") && it.name != "FirestoreSchema" }
            .filter { file -> VOID_NAME.containsMatchIn(file.text) },
        allowed = emptySet(),
    )

    @Test
    fun testsBuildSampleDataWithTheSharedFixtures() {
        val strays = (Konsist.scopeFromTest(moduleName = "app") + Konsist.scopeFromTest(moduleName = "domain")).files
            .filter { it.name != "Fixtures" && it.name != "ArchitectureTest" }
            .filter { file -> MODEL_CONSTRUCTOR.containsMatchIn(file.text) || NETWORK_MOCK.containsMatchIn(file.text) }
            .map { it.path.relative() }
        assertEquals(
            "Tests build domain objects with testutil/Fixtures.kt in domain/src/testFixtures (aCircle, aMember, aDeposit, ...) and use FakeNetworkMonitor, " +
                "so a new model field changes one file",
            emptyList<String>(),
            strays,
        )
    }

    @Test
    fun everyViewModelExtendsBaseViewModel() {
        production.classes()
            .withNameEndingWith("ViewModel")
            .filter { it.name != "BaseViewModel" }
            .assertTrue(additionalMessage = "Every ViewModel extends BaseViewModel<State, Action, Effect>") {
                it.hasParentOf(BaseViewModel::class)
            }
    }

    @Test
    fun viewModelsNeverTouchContext() = assertViolatorsAre(
        rule = "ViewModels never use android.content.Context (emit UiText instead)",
        violators = files.inLayer("presentation")
            .filter { it.name.endsWith("ViewModel") }
            .filter { file -> file.imports.any { it.name == "android.content.Context" } },
        allowed = emptySet(),
    )

    @Test
    fun presentationNeverShowsThrowableMessages() = assertViolatorsAre(
        rule = "never show Throwable.message; map the error with toUiText() (presentation/common/ErrorText.kt)",
        violators = files.inLayer("presentation").filter { file ->
            THROWABLE_MESSAGE.containsMatchIn(file.text)
        },
        allowed = emptySet(),
    )

    @Test
    fun effectsAreCollectedWithCollectEffects() = assertViolatorsAre(
        rule = "carry out a ViewModel's effects with CollectEffects(viewModel.uiEffect) { … } (presentation/common/CollectEffects.kt), " +
            "not LaunchedEffect + collect or repeatOnLifecycle",
        violators = files.inLayer("presentation")
            .filter { it.path.relative() != "presentation/common/CollectEffects.kt" }
            .filter { file -> EFFECT_COLLECTION.containsMatchIn(file.text) },
        allowed = emptySet(),
    )

    @Test
    fun screensShowMessagesThroughScreenWithSnackbar() = assertViolatorsAre(
        rule = "a screen shows messages with rememberScreenMessages() and ScreenWithSnackbar (presentation/components/ScreenWithSnackbar.kt); " +
            "messages.show(...) never holds up the effects behind it",
        violators = files.inLayer("presentation/screens").filter { file ->
            SNACKBAR_PLUMBING.containsMatchIn(file.text)
        },
        allowed = emptySet(),
    )

    @Test
    fun routeArgumentsAreReadWithToRouteInTheViewModel() = assertViolatorsAre(
        rule = "a ViewModel reads its route with savedStateHandle.toRoute<ScreenRoute.X>(), and a screen inside the " +
            "circle graph reads the circle with savedStateHandle.toRoute<ScreenRoute.Circle>() (circleScreen in " +
            "presentation/navigation/ puts it there); no keys, no Init actions, route composables take no route " +
            "arguments, and only presentation/navigation/ looks up back-stack entries or swaps the ViewModel owner",
        violators = files.inLayer("presentation").filter { file ->
            ROUTE_ARGUMENT_BY_KEY.containsMatchIn(file.text) ||
                INIT_ACTION.containsMatchIn(file.text) ||
                (!file.name.endsWith("ViewModel") && file.text.contains(".toRoute<")) ||
                (!file.path.relative().startsWith("presentation/navigation/") && NAVIGATION_PLUMBING.containsMatchIn(file.text))
        },
        allowed = emptySet(),
    )

    @Test
    fun onlyBaseViewModelObservesConnectivity() = assertViolatorsAre(
        rule = "set the offline flag with observeConnectivity(networkMonitor) { copy(isOffline = it) } from BaseViewModel",
        violators = files.inLayer("presentation")
            .filter { it.path.relative() != "presentation/common/BaseViewModel.kt" }
            .filter { it.text.contains(".isOnline") },
        allowed = emptySet(),
    )

    @Test
    fun everyScreenViewModelHasAContract() = assertViolatorsAre(
        rule = "each screen's XViewModel.kt sits next to an XContract.kt (State, Action, Effect)",
        violators = files.inLayer("presentation/screens")
            .filter { it.name.endsWith("ViewModel") }
            .filter { file ->
                val contract = File(file.path).resolveSibling(file.name.removeSuffix("ViewModel") + "Contract.kt")
                !contract.isFile
            },
        allowed = emptySet(),
    )

    @Test
    fun everyUseCaseIsOneInvokableOperation() {
        production.classes()
            .withNameEndingWith("UseCase")
            .assertTrue(additionalMessage = "A use case lives in domain/usecase and exposes operator fun invoke") {
                it.resideInPackage("$APP.domain.usecase") &&
                    it.functions().any { function -> function.name == "invoke" && function.hasOperatorModifier }
            }
    }

    @Test
    fun moneyIsNeverFloatingPoint() {
        val moneyName = Regex("(?i).*(amount|balance|total|deposit|expense|contribut|target).*")
        val floating = setOf("Double", "Float", "Double?", "Float?")
        val properties = production.properties(includeNested = true)
            .filter { moneyName.matches(it.name) && it.type?.name in floating }
            .map { "${it.name}: ${it.type?.name} (${it.path.relative()})" }
        val parameters = (production.functions(includeNested = true, includeLocal = true).flatMap { it.parameters } +
            production.classes(includeNested = true).flatMap { it.primaryConstructor?.parameters.orEmpty() })
            .filter { moneyName.matches(it.name) && it.type.name in floating }
            .map { "${it.name}: ${it.type.name} (${it.path.relative()})" }
        assertEquals("Invariant 1: money is a whole-number Long, never Double or Float", emptyList<String>(), properties + parameters)
    }

    @Test
    fun timeComesFromClock() = assertViolatorsAre(
        rule = "read the time through core/common/Clock (inject it), not System.currentTimeMillis()",
        violators = files.filter { it.text.contains("System.currentTimeMillis") },
        allowed = setOf(
            "core/common/Clock.kt", // Clock.SYSTEM: the one real clock
            // Composables have no injected clock. These read the time only for date-picker bounds
            // and the "Today" label; ViewModels and use cases pass Clock's time instead.
            "core/common/DateUtils.kt",
            "presentation/screens/newentry/NewEntrySheet.kt",
            // A UI-state default for previews and tests; the ViewModel sets the date from Clock on open.
            "presentation/screens/newentry/NewEntryContract.kt",
        ),
    )

    private fun assertViolatorsAre(rule: String, violators: List<KoFileDeclaration>, allowed: Set<String>) {
        val actual = violators.map { it.path.relative() }.toSortedSet()
        val newOnes = actual - allowed
        val fixed = allowed - actual
        val message = buildString {
            append("Rule: ").append(rule).append('\n')
            if (newOnes.isNotEmpty()) append("New violations (fix them; don't add them to the allow-list):\n  ")
                .append(newOnes.joinToString("\n  ")).append('\n')
            if (fixed.isNotEmpty()) append("Fixed, so remove from the allow-list:\n  ")
                .append(fixed.joinToString("\n  ")).append('\n')
        }
        assertEquals(message, allowed.toSortedSet(), actual)
    }

    private fun List<KoFileDeclaration>.inLayer(layer: String) =
        filter { it.path.relative().startsWith("$layer/") }

    /** The path below com/fundcircle/app/, for :app (src/…/java) and :domain (src/…/kotlin) alike. */
    private fun String.relative() = replace('\\', '/').replace(SOURCE_ROOT, "")

    private companion object {
        const val APP = "com.fundcircle.app"

        /** Everything up to and including com/fundcircle/app/ in a source path. */
        val SOURCE_ROOT = Regex("""^.*/(?:java|kotlin)/com/fundcircle/app/""")

        /** The app-wide types that live in :domain because the use cases need them (ADR 0008). */
        val DOMAIN_MODULE_CORE_TYPES = setOf("core/common/Clock.kt", "core/network/NetworkMonitor.kt")

        val CIRCLE_WRITE_REPOSITORIES = listOf("Fund", "Member", "Transaction", "Account")
            .map { "$APP.domain.repository.${it}Repository" }

        /** A Firestore name written as a string literal: `collection("funds")`, `"memberEmails" to x`, ... */
        val FIRESTORE_NAME_LITERAL = Regex(
            """(collection|collectionGroup|document|whereEqualTo|whereArrayContains|whereGreaterThan|orderBy|getString|getLong|getBoolean)\("|"[A-Za-z_]+" to """
        )

        /** A test calling a domain model's constructor instead of its builder in testutil/Fixtures.kt. */
        val MODEL_CONSTRUCTOR = Regex("""(?<![\w.])(CircleMember|Deposit|Expense|FundCircle|UserSession|MemberKyc|TransactionItem)\(""")

        /** A hand-made NetworkMonitor mock instead of FakeNetworkMonitor. */
        val NETWORK_MOCK = Regex("""NetworkMonitor = mockk|isOnline \} returns""")

        /** A property, local or parameter declared as `memberId` (named arguments to a DTO are fine). */
        val AMBIGUOUS_MEMBER_ID = Regex("""\b(?:val|var)\s+memberId\b|\bmemberId\s*:\s*[A-Z]""")
        val RAW_FAILURE = Regex("""\b(?:IllegalStateException|IllegalArgumentException)\(|\b(?:checkNotNull|requireNotNull|error)\(""")
        val VOID_NAME = Regex("""\bisVoid\b|\b[Vv]oid(?:ed)?[A-Z]\w*|\w+Voided\b""")

        /** `viewModel.uiEffect.collect`, `effects.collect`, or a hand-made lifecycle-aware collector. */
        val EFFECT_COLLECTION = Regex("""\w*[eE]ffects?\.collect\b|repeatOnLifecycle""")

        /** A screen holding its own snackbar host or calling showSnackbar (which suspends) itself. */
        val SNACKBAR_PLUMBING = Regex("""SnackbarHostState|SnackbarHost\(|showSnackbar\(""")

        /** `savedStateHandle["fundId"]`, `savedStateHandle.get<String>(KEY_FUND_ID)`, or a `KEY_…` constant. */
        val ROUTE_ARGUMENT_BY_KEY = Regex("""savedStateHandle\s*(\[|\.get\b)|const val KEY_\w+""")

        /** A route screen told its arguments by an action instead of reading its route. */
        val INIT_ACTION = Regex("""data class Init(ialize)?\(""")

        /** Reading another back-stack entry, or giving a screen's ViewModels a different owner. */
        val NAVIGATION_PLUMBING = Regex("""getBackStackEntry|LocalViewModelStoreOwner\s+provides""")

        /** `error.message`, `e.message`, `throwable.message` and the like, or a bare `message?.` fallback. */
        val THROWABLE_MESSAGE = Regex("""\b(error|e|t|throwable|exception|cause|failure)\.message\b|^\s*else -> message\?""", RegexOption.MULTILINE)
    }
}
