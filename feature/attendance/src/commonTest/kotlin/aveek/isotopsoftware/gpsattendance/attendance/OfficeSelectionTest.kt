package aveek.isotopsoftware.gpsattendance.attendance

import aveek.isotopsoftware.gpsattendance.attendance.data.KeyValueOfficeRepository
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.AttendanceError
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.Office
import aveek.isotopsoftware.gpsattendance.attendance.domain.repository.OfficeRepository
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.GetOfficesUseCase
import aveek.isotopsoftware.gpsattendance.core.result.AppResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import aveek.isotopsoftware.gpsattendance.attendance.presentation.fixed4
import aveek.isotopsoftware.gpsattendance.attendance.presentation.toUi
import aveek.isotopsoftware.gpsattendance.core.location.GeoPoint
import aveek.isotopsoftware.gpsattendance.core.storage.InMemoryKeyValueStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import aveek.isotopsoftware.gpsattendance.attendance.presentation.AttendanceText
import aveek.isotopsoftware.gpsattendance.core.text.TextArg
import aveek.isotopsoftware.gpsattendance.core.text.UiText

class OfficeSelectionTest {

    private val hq = Office("hq", "Head Office", GeoPoint(3.1299, 101.6271), radiusMeters = 100.0)
    private val branch = Office("br", "Branch", GeoPoint(2.9213, 101.6559), radiusMeters = 150.0)

    @Test
    fun nothingIsChosenAtFirst() = runTest {
        val repository = KeyValueOfficeRepository(InMemoryKeyValueStore(), listOf(hq, branch))
        assertNull(repository.selectedOffice("7").first())
    }

    @Test
    fun theChoiceIsSavedWithItsLocationAndSurvivesARestart() = runTest {
        val store = InMemoryKeyValueStore()
        KeyValueOfficeRepository(store, listOf(hq, branch)).selectOffice("7", branch)

        // A new repository on the same store, as after an app restart
        val restarted = KeyValueOfficeRepository(store, listOf(hq, branch))

        assertEquals(branch, restarted.selectedOffice("7").first())
        assertNull(restarted.selectedOffice("8").first()) // each employee chooses their own
    }

    @Test
    fun observersSeeANewChoice() = runTest {
        val repository = KeyValueOfficeRepository(InMemoryKeyValueStore(), listOf(hq, branch))
        repository.selectOffice("7", hq)
        repository.selectOffice("7", branch)
        assertEquals(branch, repository.selectedOffice("7").first())
    }

    @Test
    fun theCompanysCurrentOfficeRecordWinsOverTheSavedCopy() = runTest {
        val store = InMemoryKeyValueStore()
        KeyValueOfficeRepository(store, listOf(hq)).selectOffice("7", hq)
        val moved = hq.copy(location = GeoPoint(3.2, 101.7))

        assertEquals(moved, KeyValueOfficeRepository(store, listOf(moved)).selectedOffice("7").first())
        // An office no longer listed falls back to what was saved
        assertEquals(hq, KeyValueOfficeRepository(store, emptyList()).selectedOffice("7").first())
    }

    @Test
    fun unreadableSavedOfficeMeansChooseAgain() = runTest {
        val store = InMemoryKeyValueStore().apply { putString("selected_office.7", "not json") }
        assertNull(KeyValueOfficeRepository(store, listOf(hq)).selectedOffice("7").first())
    }

    @Test
    fun officesThatCanNotBeLoadedAreATypedFailure() = runTest {
        val failing = object : OfficeRepository {
            override suspend fun offices(): List<Office> = error("backend down")
            override fun selectedOffice(userId: String): Flow<Office?> = flowOf(null)
            override suspend fun selectOffice(userId: String, office: Office) = Unit
        }

        val result = GetOfficesUseCase(failing)()

        assertEquals(AppResult.Failure(AttendanceError.OfficesUnavailable), result)
        assertEquals(AppResult.Success(listOf(hq)), GetOfficesUseCase(KeyValueOfficeRepository(InMemoryKeyValueStore(), listOf(hq)))())
    }

    @Test
    fun pickerRowShowsCoordinatesAndRadius() {
        val row = hq.toUi(selectedId = "hq")
        assertTrue(row.isSelected)
        assertEquals(
            UiText(AttendanceText.OFFICE_DETAIL, TextArg.Plain("3.1299"), TextArg.Plain("101.6271"), TextArg.Number(100)),
            row.detail,
        )
        assertEquals("-0.5000", (-0.5).fixed4())
        assertEquals("101.0001", 101.00006.fixed4())
    }
}
