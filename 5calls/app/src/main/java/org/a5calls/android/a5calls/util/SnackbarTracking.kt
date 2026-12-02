package org.a5calls.android.a5calls.util

import com.google.android.material.snackbar.Snackbar

interface SnackbarTracking {
    fun constructSnackbar(messageResource: Int, duration: Int, shouldDismissOthers: Boolean): Snackbar?
}
