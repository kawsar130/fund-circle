package com.fundcircle.app.architecture

import com.fundcircle.app.presentation.common.BaseViewModel
import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.declaration.KoFileDeclaration
import com.lemonappdev.konsist.api.ext.list.withNameEndingWith
import com.lemonappdev.konsist.api.verify.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/**
 * The layer and naming rules of AGENTS.md (sections 2 and 5), as tests.
 *
 * Some rules start with an allow-list of the files that break them today; each entry names its
 * audit item (docs/audits/2026-12-06-agentic-readiness-audit.md). An allow-list may only shrink:
 * a new file that breaks the rule fails the test, and so does an entry whose file has been fixed,
 * so the list always says exactly what is left to do. Paths are relative to com/fundcircle/app/.
 */
class ArchitectureTest {

    private val production = Konsist.scopeFromProduction(moduleName = "app")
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
        allowed = setOf(
            "domain/usecase/GenerateReportCsvUseCase.kt", // A1: imports data.reports.LedgerCsvGenerator
        ),
    )

    @Test
    fun presentationNeverImportsData() = assertViolatorsAre(
        rule = "presentation imports domain and core, never data",
        violators = files.inLayer("presentation").filter { file ->
            file.imports.any { it.name.startsWith("$APP.data.") }
        },
        allowed = setOf(
            "presentation/screens/auth/AuthScreen.kt", // A2: GoogleAuthClient
            "presentation/screens/account/DeleteAccountScreen.kt", // A2: GoogleAuthClient
            "presentation/screens/hub/CircleHubViewModel.kt", // A2: SessionLocalDataSource
            "presentation/screens/ledger/LedgerViewModel.kt", // A2: ReportFileManager
        ),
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
        allowed = setOf(
            // Falls back to a one-off query by the FC- display code when the document ID misses (N1).
            "data/datasource/remote/MemberRemoteDataSourceImpl.kt",
        ),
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
    fun effectHandlersNeverWaitOnSnackbars() = assertViolatorsAre(
        rule = "in an effect handler, launch the snackbar (scope.launch { showSnackbar(...) }); " +
            "showSnackbar suspends until the message goes, so effects queued behind it (Back, navigation) run late",
        violators = files.inLayer("presentation").filter { file ->
            BLOCKING_SNACKBAR.containsMatchIn(file.text)
        },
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
            "core/common/Clock.kt", // the one real clock
            // N6: still call the system clock directly.
            "core/common/DateUtils.kt",
            "data/datasource/remote/AccountRemoteDataSourceImpl.kt",
            "data/datasource/remote/AuthRemoteDataSourceImpl.kt",
            "data/datasource/remote/FundRemoteDataSourceImpl.kt",
            "data/datasource/remote/MemberRemoteDataSourceImpl.kt",
            "data/datasource/remote/TransactionRemoteDataSourceImpl.kt",
            "data/reports/ReportFileManager.kt",
            "data/repository/FundRepositoryImpl.kt",
            "data/repository/MemberRepositoryImpl.kt",
            "domain/usecase/RecordDepositUseCase.kt",
            "domain/usecase/RecordExpenseUseCase.kt",
            "domain/usecase/UpdateMemberKycUseCase.kt",
            "presentation/screens/profile/ProfileEditViewModel.kt",
            "presentation/screens/transaction/RecordTransactionContract.kt",
            "presentation/screens/transaction/RecordTransactionSheet.kt",
            "presentation/screens/transaction/RecordTransactionViewModel.kt",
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

    private fun String.relative() = replace('\\', '/').substringAfter("/java/com/fundcircle/app/")

    private companion object {
        const val APP = "com.fundcircle.app"

        /** A Firestore name written as a string literal: `collection("funds")`, `"memberEmails" to x`, ... */
        val FIRESTORE_NAME_LITERAL = Regex(
            """(collection|collectionGroup|document|whereEqualTo|whereArrayContains|whereGreaterThan|orderBy|getString|getLong|getBoolean)\("|"[A-Za-z_]+" to """
        )

        /** A `when` branch on an effect (`is XUiEffect.Y ->`) that calls showSnackbar directly instead of launching it. */
        val BLOCKING_SNACKBAR = Regex("""UiEffect\.\w+\s*->\s*\w*[sS]nackbar\w*\.showSnackbar\(""")

        /** `error.message`, `e.message`, `throwable.message` and the like, or a bare `message?.` fallback. */
        val THROWABLE_MESSAGE = Regex("""\b(error|e|t|throwable|exception|cause|failure)\.message\b|^\s*else -> message\?""", RegexOption.MULTILINE)
    }
}
