// SPDX-License-Identifier: GPL-3.0-or-later

package com.ichi2.anki.browser

import android.content.DialogInterface
import androidx.appcompat.app.AlertDialog
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ichi2.anki.CardBrowser
import com.ichi2.anki.RobolectricTest
import com.ichi2.anki.browser.search.StandardSearchFragment
import com.ichi2.anki.dialogs.tags.TagsDialog
import com.ichi2.anki.settings.Prefs
import com.ichi2.anki.utils.ext.DIALOG_FRAGMENT_TAG
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull

@RunWith(AndroidJUnit4::class)
class EditTagsDialogRecreationTest : RobolectricTest() {
    @Test
    fun `edit tags dialog edits the note`() = editTags(recreate = false)

    @Test
    fun `edit tags dialog restored after recreation edits the note`() = editTags(recreate = true)

    private fun editTags(recreate: Boolean) =
        runTest {
            val note =
                addBasicNote("Tagged").apply {
                    addTag("probe")
                    flush()
                }
            Prefs.devUsingCardBrowserSearchView = true
            try {
                ActivityScenario.launch(CardBrowser::class.java).use { scenario ->
                    lateinit var browser: CardBrowser
                    scenario.onActivity { browser = it }
                    browser.viewModel.searchJob?.join()
                    advanceRobolectricLooper()
                    assertNotNull(
                        browser.cardBrowserFragment.childFragmentManager.findFragmentByTag(StandardSearchFragment.TAG),
                        "StandardSearchFragment exists before the search view is opened",
                    )
                    browser.viewModel.selectAll()?.join()
                    advanceRobolectricLooper()
                    browser.cardBrowserFragment.showEditTagsDialog()
                    advanceRobolectricLooperUntil { browser.supportFragmentManager.findFragmentByTag(DIALOG_FRAGMENT_TAG) is TagsDialog }
                    if (recreate) {
                        scenario.recreate()
                        advanceRobolectricLooper()
                        scenario.onActivity { browser = it }
                    }
                    val dialog = assertIs<TagsDialog>(browser.supportFragmentManager.findFragmentByTag(DIALOG_FRAGMENT_TAG))
                    val button = (dialog.requireDialog() as AlertDialog).getButton(DialogInterface.BUTTON_POSITIVE)
                    advanceRobolectricLooperUntil { button.isEnabled }
                    dialog.viewModel.tags.await().apply {
                        add("added")
                        check("added")
                    }
                    button.performClick()
                    advanceRobolectricLooper()
                    browser.viewModel.searchJob?.join()
                    advanceRobolectricLooper()
                    val searchTags = browser.viewModel.searchRequestFlow.value.filters.tags
                    val noteTags = col.getNote(note.id).tags.sorted()
                    assertEquals(
                        "search=[] note=[added, probe]",
                        "search=$searchTags note=$noteTags",
                        "recreate=$recreate rows=${browser.viewModel.rowCount}",
                    )
                }
            } finally {
                Prefs.devUsingCardBrowserSearchView = false
            }
        }
}
