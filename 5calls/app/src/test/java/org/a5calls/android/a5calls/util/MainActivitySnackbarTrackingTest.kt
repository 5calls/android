package org.a5calls.android.a5calls.util

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.android.material.snackbar.Snackbar
import org.a5calls.android.a5calls.R
import org.a5calls.android.a5calls.controller.MainActivity
import org.a5calls.android.a5calls.model.AccountManager
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class MainActivitySnackbarTrackingTest {

    private lateinit var activity: MainActivity

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        AccountManager.Instance.setAddress(context, "90210")
        AccountManager.Instance.setTutorialSeen(context, true)
        activity = Robolectric.buildActivity(MainActivity::class.java).create().get()
    }

    @Test
    fun testConstructSnackbar_whenSnackbarIsNull_createsAndReturnsSnackbar() {
        val snackbar = activity.constructSnackbar(
            R.string.error_email_format,
            Snackbar.LENGTH_SHORT,
            false
        )
        assertNotNull(snackbar)
    }

    @Test
    fun testConstructSnackbar_whenSnackbarExistsAndShouldDismissOthersFalse_returnsNull() {
        val snackbar1 = activity.constructSnackbar(
            R.string.error_email_format,
            Snackbar.LENGTH_SHORT,
            false
        )
        assertNotNull(snackbar1)

        val snackbar2 = activity.constructSnackbar(
            R.string.newsletter_signup_error,
            Snackbar.LENGTH_LONG,
            false
        )
        assertNull(snackbar2)
    }

    @Test
    fun testConstructSnackbar_whenSnackbarExistsAndShouldDismissOthersTrue_recreatesAndReturnsSnackbar() {
        val snackbar1 = activity.constructSnackbar(
            R.string.error_email_format,
            Snackbar.LENGTH_SHORT,
            false
        )
        assertNotNull(snackbar1)

        val snackbar2 = activity.constructSnackbar(
            R.string.newsletter_signup_error,
            Snackbar.LENGTH_LONG,
            true
        )
        assertNotNull(snackbar2)
        assertNotSame(snackbar1, snackbar2)
    }
}
