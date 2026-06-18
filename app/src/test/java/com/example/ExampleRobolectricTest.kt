package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.database.AppDatabase
import com.example.data.model.Account
import com.example.data.repository.QuestionSolverRepository
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Solusi Soal AI", appName)
  }

  @Test
  fun testAccountManagementAndLogin() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = AppDatabase.getDatabase(context)
    val dao = db.solvedQuestionDao()
    val repository = QuestionSolverRepository(context, dao)
    
    // Verify initial state
    val accounts = repository.getAccounts()
    assertEquals(4, accounts.size)
    assertEquals("Nabila Azzahra", accounts[0].name)
    assertEquals("Doni Setiawan", accounts[1].name)
    assertEquals(null, repository.getActiveAccountId())
    
    // Test login
    repository.setActiveAccountId("acc_1")
    assertEquals("acc_1", repository.getActiveAccountId())
    
    // Add custom account
    val newAccount = Account(
        id = "acc_custom",
        name = "Budi Santoso",
        email = "budi.santoso@sma1.sch.id",
        school = "SMA Negeri 1 Jakarta",
        avatarColorHex = "#EF4444"
    )
    repository.addAccount(newAccount)
    
    val updatedAccounts = repository.getAccounts()
    assertEquals(5, updatedAccounts.size)
    assertEquals("Budi Santoso", updatedAccounts[4].name)
    assertEquals("budi.santoso@sma1.sch.id", updatedAccounts[4].email)
    assertEquals("SMA Negeri 1 Jakarta", updatedAccounts[4].school)
    assertEquals("#EF4444", updatedAccounts[4].avatarColorHex)
  }
}
