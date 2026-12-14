package eu.rj.birthdays

import android.app.Application
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasScrollAction
import androidx.work.testing.WorkManagerTestInitHelper
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Ignore
import eu.rj.birthdays.data.Circle
import eu.rj.birthdays.data.DogSize
import eu.rj.birthdays.data.Entry
import eu.rj.birthdays.data.GiftIdea
import eu.rj.birthdays.data.Kind
import eu.rj.birthdays.data.Measurement
import eu.rj.birthdays.data.PetType
import eu.rj.birthdays.data.Repository
import eu.rj.birthdays.data.Sex
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

class TestApp : Application() {
    override fun onCreate() {
        super.onCreate()
        WorkManagerTestInitHelper.initializeTestWorkManager(this)
        val t = LocalDate.now()
        Repository.get(this).replaceAll(
            listOf(
                Entry(id = "mimi", kind = Kind.CAT, name = "Mimi", nickname = "Mimimaus", birthDate = t.minusYears(6), breed = "Maine Coon",
                    color = "Tabby", sex = Sex.FEMALE, neutered = true, favorite = true, gotchaDate = t.minusYears(5).minusMonths(3),
                    favoriteFood = "Thunfisch", vet = "Dr. Katz",
                    gifts = listOf(GiftIdea(text = "Neuer Kratzbaum"), GiftIdea(text = "Spielmaus", done = true)),
                    measurements = listOf(
                        Measurement(date = t.minusMonths(10), weightKg = 4.8), Measurement(date = t.minusMonths(6), weightKg = 5.1),
                        Measurement(date = t.minusMonths(3), weightKg = 5.0), Measurement(date = t.minusDays(5), weightKg = 5.35),
                    )),
                Entry(id = "anna", kind = Kind.HUMAN, name = "Anna", birthDate = t.plusDays(3).minusYears(27), circle = Circle.LOVED, relationship = "Beste Freundin", favorite = true),
                Entry(id = "mama", kind = Kind.HUMAN, name = "Mama", birthDate = t.plusDays(19).minusYears(54), circle = Circle.FAMILY),
                Entry(id = "bello", kind = Kind.DOG, name = "Bello", birthDate = t.plusDays(45).minusYears(3), breed = "Labrador Retriever", dogSize = DogSize.LARGE),
                Entry(id = "hoppel", kind = Kind.PET, name = "Hoppel", petType = PetType.RABBIT, birthDate = t.plusDays(120).minusYears(2)),
                Entry(id = "luna", kind = Kind.CAT, name = "Luna", birthDate = t.plusDays(200).minusYears(1), breed = "Britisch Kurzhaar", accent = 3),
            ),
        )
    }
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = TestApp::class, qualifiers = "w411dp-h891dp-xxhdpi")
class ScreenshotTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private fun shot(name: String) {
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/screens/$name.png")
    }

    @Test
    fun walkthrough() {
        shot("01_home")
        rule.onAllNodesWithText("Anna").onFirst().performClick()
        shot("02_detail_anna")
        rule.activity.onBackPressedDispatcher.onBackPressed()
        shot("03_home_back")
        rule.onAllNodesWithText("Mimimaus").onFirst().performClick()
        shot("04_detail_mimi")
        rule.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Gewichtstagebuch"))
        shot("05_detail_mimi_weight")
        rule.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Geschenkideen"))
        shot("06_detail_mimi_gifts")
        rule.onNodeWithText("Bearbeiten").performClick()
        shot("07_editor")
        rule.activity.onBackPressedDispatcher.onBackPressed()
        rule.activity.onBackPressedDispatcher.onBackPressed()
        shot("08_home_again")
        rule.onNodeWithText("Kalender").performClick()
        shot("09_calendar")
        rule.onNodeWithText("Einstellungen").performClick()
        shot("10_settings")
    }
}
