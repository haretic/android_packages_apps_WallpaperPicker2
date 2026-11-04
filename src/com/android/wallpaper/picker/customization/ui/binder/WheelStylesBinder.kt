/*
 * Copyright (C) 2026 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.wallpaper.picker.customization.ui.binder

import android.graphics.Point
import android.graphics.Rect
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.core.view.isVisible
import androidx.core.widget.NestedScrollView
import com.android.wallpaper.R
import com.android.wallpaper.picker.customization.ui.util.CustomizationOptionUtil.CustomizationOption
import com.android.wallpaper.picker.preview.ui.view.ClickableMotionLayout

class WheelStylesBinder(private val view: View, private val displaySize: Point) {
    private val primary: NestedScrollView = view.requireViewById(R.id.wheel_styles_scroll_view)
    private val secondary: NestedScrollView =
        view.requireViewById(R.id.wheel_styles_secondary_scroll_view)
    private val content: LinearLayout = view.requireViewById(R.id.wheel_styles_content)
    private val previewHeader: View = view.requireViewById(R.id.preview_header)
    private val previewContainer: FrameLayout =
        view.requireViewById(R.id.wheel_styles_secondary_preview)
    private val preview: ClickableMotionLayout = view.requireViewById(R.id.preview_pager)
    private val previewCards =
        listOf(R.id.lock_preview, R.id.home_preview).map {
            view.requireViewById<View>(it).requireViewById<View>(R.id.preview_card)
        }
    private var primaryFocus: View? = null

    init {
        preview.shouldInterceptTouch = false
        view.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> updatePreviewSize() }
        view.requireViewById<View>(R.id.lock_preview_label_container)
            .addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> updatePreviewSize() }
    }

    fun bind(
        homeEntries: List<Pair<CustomizationOption, View>>,
        lockEntries: List<Pair<CustomizationOption, View>>,
    ) {
        val navButton: View = view.requireViewById(R.id.nav_button)
        val wallpaperButton: View = view.requireViewById(R.id.wheel_styles_wallpaper_button)
        val entries =
            listOf(navButton) + previewCards + wallpaperButton +
                (homeEntries + lockEntries).map { it.second }
        entries.forEachIndexed { index, entry ->
            if (entry.id == View.NO_ID || entry in previewCards) entry.id = View.generateViewId()
            entry.isFocusable = true
            entry.isFocusableInTouchMode = true
            if (entry is ViewGroup) entry.descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
            entry.foreground = entry.context.getDrawable(R.drawable.wheel_styles_focus)
            entry.setOnFocusChangeListener { _, hasFocus ->
                if (hasFocus && primary.isVisible) {
                    primaryFocus = entry
                    entry.requestRectangleOnScreen(Rect(0, 0, entry.width, entry.height), false)
                }
            }
            entry.setOnKeyListener { _, keyCode, event ->
                if (!primary.isVisible) return@setOnKeyListener false
                when (keyCode) {
                    KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> {
                        if (event.action == KeyEvent.ACTION_DOWN) {
                            val candidates =
                                if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) entries.drop(index + 1)
                                else entries.take(index).asReversed()
                            candidates.firstOrNull { it.isShown && it.isEnabled }?.requestFocus()
                        }
                        true
                    }
                    KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_DPAD_CENTER -> {
                        if (event.action == KeyEvent.ACTION_UP && !event.isCanceled) {
                            entry.performClick()
                        }
                        true
                    }
                    else -> false
                }
            }
        }
        entries.forEachIndexed { index, entry ->
            entry.nextFocusUpId = entries.getOrElse(index - 1) { entry }.id
            entry.nextFocusDownId = entries.getOrElse(index + 1) { entry }.id
            entry.nextFocusForwardId = entries.getOrElse(index + 1) { entry }.id
        }
        updatePreviewSize()
    }

    fun showPrimary(): Boolean {
        if (!secondary.isVisible) return false
        primary.isVisible = true
        (previewHeader.parent as ViewGroup).removeView(previewHeader)
        content.addView(previewHeader, 0)
        secondary.isVisible = false
        previewCards.forEach { it.isFocusable = true }
        updatePreviewSize()
        primaryFocus?.let { entry -> entry.post { entry.requestFocus() } }
        return true
    }

    fun showSecondary(sheet: View) {
        val sheetContainer: FrameLayout =
            view.requireViewById(R.id.customization_option_floating_sheet_container)
        if (secondary.isVisible && sheet.parent == sheetContainer) return
        if (primary.isVisible) primaryFocus = view.findFocus() ?: primaryFocus
        secondary.isVisible = true
        if (previewHeader.parent != previewContainer) {
            (previewHeader.parent as ViewGroup).removeView(previewHeader)
            previewContainer.addView(previewHeader)
        }
        primary.isVisible = false
        previewCards.forEach { it.isFocusable = false }
        sheetContainer.removeAllViews()
        (sheet.parent as? ViewGroup)?.removeView(sheet)
        sheetContainer.addView(sheet)
        sheetContainer.isVisible = true
        updatePreviewSize()
        secondary.scrollTo(0, 0)
        sheet.post { sheet.getFocusables(View.FOCUS_FORWARD).firstOrNull()?.requestFocus() }
    }

    private fun updatePreviewSize() {
        if (view.width == 0 || view.height == 0) return
        val density = view.resources.displayMetrics.density
        val cardWidth = ((view.width - 44 * density) / 2).coerceAtLeast(1f)
        val cardHeight = cardWidth * displaySize.y / displaySize.x.coerceAtLeast(1)
        val maxHeight =
            if (secondary.isVisible || view.width > view.height) view.height / 3
            else cardHeight.toInt()
        val caption: View = view.requireViewById(R.id.lock_preview_label_container)
        val height = cardHeight.toInt().coerceAtMost(maxHeight) + caption.height
        if (preview.layoutParams.height != height) {
            preview.layoutParams = preview.layoutParams.apply { this.height = height }
        }
    }
}
