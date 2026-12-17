package app.gamenative.externaldisplay

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import app.gamenative.ui.screen.wow.GamePath
import app.gamenative.ui.screen.wow.WowFlavor
import com.winlator.xserver.XKeycode
import org.json.JSONObject
import java.io.File

/**
 * The settings screen of the second-screen pad. Everything is written to [PadSettings] as soon as it
 * changes. Layout and look changes show up on the pad itself when this screen is closed.
 *
 * Built in code like the rest of the pad, with the same gold-on-dark look.
 */
class ExternalPadSettingsView(
    context: Context,
    private val theme: PadTheme,
) : ScrollView(context) {

    /** Set by the pad: shows the on-screen keyboard to type text (prompt, starting text, max length, result). */
    var onRequestText: ((String, String, Int, (String) -> Unit) -> Unit)? = null

    /** Set by the pad: switches to edit-layout mode, where buttons are changed right on the pad. */
    var onEditLayout: (() -> Unit)? = null

    /** While a button is edited from the pad, where to go when its screen is done. Null when opened from the settings. */
    private var editReturn: (() -> Unit)? = null

    private val density = resources.displayMetrics.density
    private val content = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }

    init {
        setBackgroundColor(theme.background)
        isFillViewport = false
        val side = dp(8)
        content.setPadding(side, dp(4), side, side)
        addView(content, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        showMain()
    }

    // Screens

    private fun showMain() {
        content.removeAllViews()
        scrollTo(0, 0)

        section("Edit layout") {
            addView(note("Change the pad right where it is drawn: tap a button to rename, remap, recolor or hide it, drag buttons and panels to reorder them, and bring hidden buttons back."))
            addView(rowOf(button("Edit layout") { onEditLayout?.invoke() }, filler = 2))
        }

        section("Pad layout", collapsible = true) {
            addView(cycleRow("Tab bar", PadSettings.TAB_POS, listOf("Top", "Bottom")))
            addView(toggleRow(listOf("Swap sides (pages on the right)" to PadSettings.SWAP_SIDES)))
            addView(toggleRow(listOf("Swap sides (tabs on the right)" to PadSettings.SWAP_TABS)))
            addView(toggleRow(listOf("Show all pages side by side" to PadSettings.SIDE_BY_SIDE)))
            addView(note("Side by side puts Interface, Target and Utility next to each other in one column each. Each column shows its first 10 buttons, in the order set under \"Buttons shown\" (hidden buttons are skipped), so move the ones you want to the top. The header bar goes away: the Settings, Trackpad and Keyboard buttons move to the top of the right-hand column (the header comes back while the trackpad, keyboard or settings are open). The page area is made wider."))
            addView(note("Pages shown side by side (switch one off to hide the whole page; at least one always shows):"))
            addView(toggleRow(listOf("Interface" to PadSettings.SIDE_SHOW_INTERFACE, "Target" to PadSettings.SIDE_SHOW_TARGET, "Utility" to PadSettings.SIDE_SHOW_UTILITY)))
            addView(sliderRow("Page area width", PadSettings.PAGE_WIDTH, 60, 200) { "$it%" })
            addView(note("Order of the panels in the right-hand column, top to bottom. Panels that are switched off are skipped."))
            val panelList = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
            addView(panelList)
            fillPanelOrder(panelList)
        }
        section("Number block", collapsible = true) {
            addView(toggleRow(listOf("Show 1-9 0 - =" to PadSettings.SEC_NUMBERS)))
            addView(note("With all three at 0% the numbers look like the other buttons; 100% is the standard bold number look. The panel behind the numbers follows Outline and Face."))
            addView(sliderRow("Outline", PadSettings.NUM_OUTLINE, 0, 100) { "$it%" })
            addView(sliderRow("Face", PadSettings.NUM_FACE, 0, 100) { "$it%" })
            addView(sliderRow("Recess", PadSettings.NUM_RECESS, 0, 100) { "$it%" })
        }
        section("Modifier keys", collapsible = true) {
            val orders = listOf("Shift, Ctrl, Alt", "Shift, Alt, Ctrl", "Ctrl, Shift, Alt", "Ctrl, Alt, Shift", "Alt, Shift, Ctrl", "Alt, Ctrl, Shift")
            addView(cycleRow("Order", PadSettings.MOD_ORDER, orders))
            addView(note("Keys shown in the pad row. With none on, the row is hidden. The trackpad always has all three."))
            addView(toggleRow(listOf("Shift" to PadSettings.MOD_SHIFT, "Ctrl" to PadSettings.MOD_CTRL, "Alt" to PadSettings.MOD_ALT)))
            addView(sliderRow("Row height", PadSettings.MOD_HEIGHT, 50, 200) { "$it%" })
            addView(sliderRow("Double-tap lock", PadSettings.DOUBLE_TAP_MS, 200, 600) { "$it ms" })
        }
        section("Modifier glow", collapsible = true) {
            addView(toggleRow(listOf("Glow on buttons a modifier affects" to PadSettings.MOD_GLOW)))
            addView(sliderRow("Glow intensity", PadSettings.MOD_GLOW_LEVEL, 10, 100) { "$it%" })
            addView(note("Glow color for each modifier, from the swatches or a custom color. A color also becomes that modifier button's color. Default keeps the usual look."))
            listOf("Shift" to PadSettings.MOD_GLOW_SHIFT, "Ctrl" to PadSettings.MOD_GLOW_CTRL, "Alt" to PadSettings.MOD_GLOW_ALT)
                .forEach { (name, key) -> addView(glowColorRow(name, key)) }
        }
        section("Extra Buttons", collapsible = true) {
            addView(toggleRow(listOf("Show Extra Buttons panel" to PadSettings.EXTRA_ON)))
            addView(toggleRow(listOf("Modifier keys affect Extra Buttons" to PadSettings.EXTRA_MODS)))
            addView(sliderRow("Buttons shown", PadSettings.EXTRA_N, 1, 10) { "$it" })
            addView(toggleRow(listOf("Split into two rows" to PadSettings.EXTRA_TWO_ROWS)))
            addView(sliderRow("Panel height", PadSettings.EXTRA_HEIGHT, 50, 250) { "$it%" })
            addView(note("Ex1 to Ex5 start on F8 to F12. Ex6 to Ex10 start on Shift+F8 to Shift+F12. Remap them under \"Remap, rename, and recolor buttons\"."))
        }
        section("Chat Buttons", collapsible = true) {
            addView(toggleRow(listOf("Show Chat Buttons panel" to PadSettings.CHAT_ON)))
            addView(sliderRow("Panel height", PadSettings.CHAT_HEIGHT, 50, 250) { "$it%" })
            addView(note("Chat opens the chat box, Slash starts a slash command, Reply answers the last whisper and Close backs out. Remap them under \"Remap, rename, and recolor buttons\"."))
        }
        section("Buttons shown", collapsible = true) {
            addView(note("Tap a name to hide or show that button. Use the arrows to move it up or down inside its page. The number block and Extra Buttons have their own settings above."))
            ExternalActionBarView.PAGE_IDS.forEach { group ->
                addView(note(ExternalActionBarView.groupTitle(group).replaceFirstChar { it.uppercase() }))
                val list = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
                addView(list)
                fillButtonList(list, group)
            }
            addView(rowOf(button("Reset button order") {
                PadSettings.clearOrder()
                showMain()
            }, filler = 2))
        }
        section("Look and feel", collapsible = true) {
            addView(sliderRow("Muted borders", PadSettings.MUTED, 0, 100) { "$it" })
            addView(sliderRow("Backing panels", PadSettings.PANEL_LEVEL, 0, 200) { "$it%" })
            addView(sliderRow("Panel gap", PadSettings.PANEL_GAP, 0, 8) { "${it * 2} dp" })
            addView(sliderRow("Panel padding", PadSettings.PANEL_PAD, 0, 8) { "$it dp" })
            addView(sliderRow("Button gap", PadSettings.BUTTON_GAP, 0, 6) { "${it * 2} dp" })
            addView(sliderRow("Label size", PadSettings.LABEL_SCALE, 80, 140) { "$it%" })
            addView(cycleRow("Haptics", PadSettings.HAPTICS, listOf("Off", "Light", "Normal", "Strong")))
        }
        section("Keyboard", collapsible = true) {
            addView(toggleRow(listOf("Pop-up when a key is pressed" to PadSettings.KB_POPUP)))
            addView(sliderRow("Pop-up hold time", PadSettings.KB_POPUP_MS, 0, 300) { if (it == 0) "Off" else "$it ms" })
            addView(sliderRow("Pop-up opacity", PadSettings.KB_POPUP_ALPHA, 20, 100) { "$it%" })
            addView(sliderRow("Key height", PadSettings.KB_HEIGHT, 70, 110) { "$it%" })
            addView(sliderRow("Key border intensity", PadSettings.KB_BORDER, 0, 100) { "$it%" })
            addView(sliderRow("Caps double-tap time", PadSettings.KB_CAPS_MS, 150, 600) { "$it ms" })
            addView(note("100% is the standard key height, applied the next time the keyboard opens. Double-tap the Shift key within the double-tap time to switch Caps on or off."))
        }
        section("Trackpad", collapsible = true) {
            addView(sliderRow("Speed", PadSettings.TP_SPEED, 1, 20) { tenths(it) })
            addView(sliderRow("Acceleration", PadSettings.TP_ACCEL, 10, 30) { tenths(it) })
            addView(toggleRow(listOf("Tap to click" to PadSettings.TP_TAP)))
            addView(sliderRow("Click wait for double tap", PadSettings.CLICK_WAIT_MS, 0, 300) { if (it == 0) "Off" else "$it ms" })
            addView(toggleRow(listOf("Scroll area" to PadSettings.SCROLLBAR_ON, "Invert scroll" to PadSettings.SCROLLBAR_INVERT)))
            addView(cycleRow("Scroll area side", PadSettings.SCROLLBAR_SIDE, listOf("Right", "Left")))
            addView(sliderRow("Scroll area speed", PadSettings.SCROLLBAR_SPEED, 1, 10) { "$it" })
        }
        // Only shown when R3 mouse/camera toggling was switched on at launch (main screen).
        if (PadSettings.bool(PadSettings.R3_TOGGLE)) {
            section("Right-stick cursor (R3)", collapsible = true) {
                addView(toggleRow(listOf("Ring around the cursor" to PadSettings.CURSOR_RING)))
                addView(cycleRow("Ring colour", PadSettings.RING_COLOR, PadSettings.RING_COLORS.map { it.first }))
                addView(sliderRow("Ring size", PadSettings.RING_SIZE, 20, 120) { tenths(it) + "%" })
                addView(sliderRow("Ring thickness", PadSettings.RING_THICK, 50, 250) { "$it%" })
                addView(note("The ring shows on the game screen while the right stick is the cursor, and goes away in camera mode."))
                addView(note("Stick"))
                addView(sliderRow("Base speed", PadSettings.STICK_BASE, 5, 30) { tenths(it) })
                addView(sliderRow("Max speed", PadSettings.STICK_MAX, 10, 50) { tenths(it) })
                addView(sliderRow("Ramp starts at", PadSettings.STICK_RAMP, 50, 99) { "$it%" })
                addView(sliderRow("Stick deadzone", PadSettings.STICK_DEADZONE, 5, 40) { "$it%" })
                addView(note("D-pad"))
                addView(note("In cursor mode the d-pad can move the cursor, scroll (up / down and left / right, at the Scroll speed below), or keep working as a normal d-pad."))
                addView(cycleRow("D-pad does", PadSettings.DPAD_MODE, listOf("Neither", "Cursor", "Scroll")))
                addView(sliderRow("D-pad cursor base speed", PadSettings.DPAD_BASE, 5, 30) { tenths(it) })
                addView(sliderRow("D-pad cursor max speed", PadSettings.DPAD_MAX, 10, 50) { tenths(it) })
                addView(sliderRow("D-pad cursor ramp time", PadSettings.DPAD_RAMP, 1, 20) { tenths(it) + " s" })
                addView(note("Clicking. In cursor mode the buttons you turn on click instead of reaching the game. Both pairs can be on together. A or L1 is left click, B or R1 is right click, unless that pair is swapped."))
                addView(toggleRow(listOf("A / B click" to PadSettings.CLICK_AB, "Swap A / B" to PadSettings.AB_SWAP)))
                addView(toggleRow(listOf("L1 / R1 click" to PadSettings.CLICK_SHOULDERS, "Swap L1 / R1" to PadSettings.SHOULDER_SWAP)))
                addView(toggleRow(listOf("Double-tap a click button holds the click" to PadSettings.CLICK_HOLD)))
                addView(sliderRow("Double-tap speed", PadSettings.CLICK_HOLD_MS, 150, 600) { "$it ms" })
                addView(sliderRow("Click wait for double tap", PadSettings.CURSOR_CLICK_WAIT_MS, 0, 300) { if (it == 0) "Off" else "$it ms" })
                addView(note("Scrolling"))
                addView(toggleRow(listOf("Y / X scroll in cursor mode" to PadSettings.SCROLL_KEYS, "Invert Y / X scroll" to PadSettings.SCROLL_INVERT)))
                addView(sliderRow("Scroll speed", PadSettings.SCROLL_SPEED, 1, 10) { "$it" })
                addView(note("Other"))
                addView(toggleRow(listOf("Show message when the mode changes" to PadSettings.MODE_MESSAGE)))
            }
        }
        section("Triggers (L2 / R2)", collapsible = true) {
            addView(toggleRow(listOf("L2 / R2 act as modifier keys" to PadSettings.TRIGGER_MODS)))
            addView(note("L2 holds Shift and R2 holds Ctrl. Hold both for Alt. While on, the triggers no longer reach the game as gamepad triggers."))
        }
        section("Remap, rename, and recolor buttons", collapsible = true) {
            addView(rowOf(button("Choose a button to rename, remap, or recolor") { showRemap() }))
        }
        section("Profiles", collapsible = true) {
            val status = note("")
            addView(launchProfileRow())
            for (slot in 1..PadSettings.PROFILE_SLOTS) {
                addView(profileRow(slot, status))
            }
            addView(status)
        }
        section("Backup", collapsible = true) {
            val status = note("")
            addView(
                rowOf(
                    button("Export to file") {
                        status.text = runCatching {
                            val file = backupFile()
                            file.writeText(PadSettings.fullBackup().toString(2))
                            "Saved ${file.name} (settings and all profiles) in your WoW folder"
                        }.getOrElse { "Could not save the backup: ${it.message}" }
                    },
                    button("Import from file") {
                        val file = backupFile()
                        val json = runCatching { JSONObject(file.readText()) }.getOrNull()
                        if (json == null || !PadSettings.restoreFullBackup(json)) {
                            status.text = "No backup found. Looking for ${file.name} in your WoW folder"
                        } else {
                            showMain()
                        }
                    },
                ),
            )
            addView(note("Export saves the current settings, the button layout and all profile slots to one file in your WoW folder. Keep that folder outside the app's own storage so it survives a reinstall."))
            addView(status)
        }
        section("Reset", collapsible = true) {
            addView(
                rowOf(
                    button("Reset to defaults") {
                        PadSettings.resetAll()
                        showMain()
                    },
                ),
            )
        }
    }

    /** A modifier's name and a row of glow color choices. Default keeps the standard glow and button color. */
    private fun glowColorRow(name: String, key: String): LinearLayout {
        val outer = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        fun fill() {
            outer.removeAllViews()
            val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            row.addView(label(name, 44))
            COLOR_CHOICES.forEach { (_, color) ->
                row.addView(swatch(color, selected = PadSettings.glowColor(key) == color) { PadSettings.set(key, color); fill() })
            }
            row.addView(swatch(null, selected = PadSettings.glowColor(key) == null) { PadSettings.set(key, 0); fill() })
            outer.addView(row)
            outer.addView(customColorPanel(PadSettings.glowColor(key)) { color -> PadSettings.set(key, color); fill() })
        }
        fill()
        return outer
    }

    /**
     * A "Custom color…" button that opens hue, saturation and brightness sliders with a preview and an Apply button.
     * [current] is the color in use now (null for the default). It lights up when that is not one of the fixed swatches.
     */
    private fun customColorPanel(current: Int?, onApply: (Int) -> Unit): LinearLayout {
        val outer = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        val isCustom = current != null && COLOR_CHOICES.none { it.second == current }
        val hsv = FloatArray(3)
        Color.colorToHSV(current ?: 0xFFB08C40.toInt(), hsv)
        val panel = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(dp(8), 0, dp(8), dp(4))
        }
        val preview = View(context).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(36)).apply { setMargins(0, dp(2), 0, dp(2)) }
        }
        fun refreshPreview() {
            preview.background = GradientDrawable().apply {
                cornerRadius = 8 * density
                setColor(Color.HSVToColor(hsv))
                setStroke(dp(1), theme.border)
            }
        }
        fun seek(title: String, maxValue: Int, start: Int, onChange: (Int) -> Unit) = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(label(title, 90))
            addView(
                SeekBar(context).apply {
                    max = maxValue
                    progress = start
                    progressDrawable = theme.sliderTrack(density)
                    thumb = theme.sliderThumb(density)
                    splitTrack = false
                    layoutParams = LinearLayout.LayoutParams(0, dp(40), 1f)
                    setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                        override fun onProgressChanged(bar: SeekBar?, progress: Int, fromUser: Boolean) {
                            if (fromUser) { onChange(progress); refreshPreview() }
                        }
                        override fun onStartTrackingTouch(bar: SeekBar?) {}
                        override fun onStopTrackingTouch(bar: SeekBar?) {}
                    })
                },
            )
        }
        panel.addView(preview)
        panel.addView(seek("Hue", 360, hsv[0].toInt()) { hsv[0] = it.toFloat() })
        panel.addView(seek("Saturation", 100, (hsv[1] * 100).toInt()) { hsv[1] = it / 100f })
        panel.addView(seek("Brightness", 100, (hsv[2] * 100).toInt()) { hsv[2] = it / 100f })
        panel.addView(rowOf(button("Use this color") { onApply(Color.HSVToColor(hsv)) }))
        refreshPreview()
        outer.addView(
            rowOf(
                button("Custom color\u2026", active = isCustom) {
                    panel.visibility = if (panel.visibility == View.VISIBLE) View.GONE else View.VISIBLE
                },
            ),
        )
        outer.addView(panel)
        return outer
    }

    /** The right column's panels in their current order, each with Up / Down arrows. Rebuilds itself on a move. */
    private fun fillPanelOrder(list: LinearLayout) {
        list.removeAllViews()
        val defaults = ExternalActionBarView.PANEL_LABELS
        val labels = PadSettings.ordered(ExternalActionBarView.PANELS, defaults)
        fun arrow(text: String, panel: String, delta: Int) = button(text) {
            PadSettings.move(ExternalActionBarView.PANELS, defaults, panel, delta)
            fillPanelOrder(list)
        }.apply { layoutParams = LinearLayout.LayoutParams(dp(48), ViewGroup.LayoutParams.WRAP_CONTENT).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) } }
        labels.forEach { panel ->
            val name = label(panel, 140).apply { gravity = Gravity.CENTER_VERTICAL; minHeight = dp(36) }
            list.addView(rowOf(name, arrow("\u25B2", panel, -1), arrow("\u25BC", panel, 1)))
        }
    }

    /** One row per button of [group], in its current order: a show/hide toggle and Up / Down arrows. Rebuilds itself on a move. */
    private fun fillButtonList(list: LinearLayout, group: String) {
        list.removeAllViews()
        val defaults = ExternalActionBarView.defaultLabels(group)
        val labels = PadSettings.ordered(group, defaults)
        fun arrow(text: String, delta: Int) = button(text) {
            PadSettings.move(group, defaults, it.tag as String, delta)
            fillButtonList(list, group)
        }.apply { layoutParams = LinearLayout.LayoutParams(dp(48), ViewGroup.LayoutParams.WRAP_CONTENT).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) } }
        labels.forEach { label ->
            val toggle = button(PadSettings.displayName(label), active = !PadSettings.isHidden(label)) { b ->
                val show = PadSettings.isHidden(label)
                PadSettings.setHidden(label, !show)
                style(b, show)
            }
            val up = arrow("\u25B2", -1).also { it.tag = label }
            val down = arrow("\u25BC", 1).also { it.tag = label }
            list.addView(rowOf(toggle, up, down))
        }
    }

    private fun showRemap() {
        content.removeAllViews()
        scrollTo(0, 0)
        section("Remap, rename, and recolor buttons") {
            addView(note("Tap a pad button, then choose the key it should send, give it a new name, or change its color."))
            addView(
                rowOf(
                    button("Back") { showMain() },
                    button("Reset all remaps") {
                        PadSettings.clearRemaps()
                        showRemap()
                    },
                    button("Reset all names") {
                        PadSettings.clearRenames()
                        showRemap()
                    },
                ),
            )
            addView(
                rowOf(
                    button("Reset all colors") {
                        PadSettings.clearColors()
                        showRemap()
                    },
                    filler = 2,
                ),
            )
        }
        val buttons = ExternalActionBarView.remappableButtons()
        section("Pad buttons") {
            buttons.chunked(4).forEach { chunk ->
                addView(
                    rowOf(
                        *chunk.map { (label, default) ->
                            val mapped = PadSettings.remapped(label)
                            val shown = PadSettings.displayName(label)
                            button(shown, active = mapped != null || PadSettings.renamed(label) != null || PadSettings.colorOf(label) != null) {
                                showKeyPicker(label, default)
                            }
                        }.toTypedArray(),
                        filler = 4 - chunk.size,
                    ),
                )
            }
        }
    }

    /** After a key is picked (or Back): the remap list, or the pad's edit mode when the button was opened from there. */
    private fun afterPick() {
        val back = editReturn
        if (back == null) {
            showRemap()
            return
        }
        editReturn = null
        showMain()
        back()
    }

    /** Opens the rename, remap and recolor screen of one pad button, for edit mode. [onDone] runs when it is finished. */
    fun openButtonEditor(label: String, onDone: () -> Unit) {
        val default = ExternalActionBarView.remappableButtons().firstOrNull { it.first == label }?.second ?: return
        editReturn = onDone
        showKeyPicker(label, default)
    }

    /** What a button sends right now, such as P or Shift+V. */
    fun sendsText(label: String): String {
        PadSettings.remapped(label)?.let { return comboLabel(it) }
        val default = ExternalActionBarView.remappableButtons().firstOrNull { it.first == label }?.second ?: return ""
        return comboLabel(defaultValue(default))
    }

    /** The trim colors offered for a button. */
    fun colorChoices(): List<Int> = COLOR_CHOICES.map { it.second }

    /** Shift, Ctrl and Alt picked for the key about to be chosen; starts from the button's current remap. */
    private val pickerMods = mutableSetOf<String>()

    private fun showKeyPicker(label: String, default: KeyCombo, keepMods: Boolean = false) {
        if (!keepMods) {
            pickerMods.clear()
            pickerMods.addAll(KeyCombo.modNames(PadSettings.remapped(label)))
        }
        content.removeAllViews()
        scrollTo(0, 0)
        section("Key for \"${PadSettings.displayName(label)}\"") {
            addView(
                rowOf(
                    button("Back") { afterPick() },
                    button("Rename", active = PadSettings.renamed(label) != null) {
                        onRequestText?.invoke("Name for \"$label\"", PadSettings.renamed(label) ?: "", MAX_NAME) { text ->
                            PadSettings.setRename(label, text)
                            showKeyPicker(label, default)
                        }
                    },
                    button("Original name") {
                        PadSettings.setRename(label, null)
                        showKeyPicker(label, default)
                    },
                    button("Default (${comboLabel(defaultValue(default))})") {
                        PadSettings.setRemap(label, null)
                        afterPick()
                    },
                ),
            )
        }
        section("Color") {
            val group = ExternalActionBarView.groupOf(label)
            addView(
                rowOf(
                    *COLOR_CHOICES.map { (_, color) ->
                        swatch(color, selected = PadSettings.colorOf(label) == color) {
                            PadSettings.setColor(listOf(label), color)
                            showKeyPicker(label, default)
                        }
                    }.toTypedArray(),
                    swatch(null, selected = PadSettings.colorOf(label) == null) {
                        PadSettings.setColor(listOf(label), null)
                        showKeyPicker(label, default)
                    },
                ),
            )
            addView(customColorPanel(PadSettings.colorOf(label)) { color ->
                PadSettings.setColor(listOf(label), color)
                showKeyPicker(label, default)
            })
            if (group != null) {
                addView(
                    rowOf(
                        button("Apply to whole group") {
                            PadSettings.setColor(ExternalActionBarView.defaultLabels(group), PadSettings.colorOf(label))
                            showKeyPicker(label, default)
                        },
                    ),
                )
            }
        }
        section("Keys") {
            addView(note("Optional: add Shift, Ctrl or Alt to the key (pick them first, then the key). To make a button hold modifiers on their own (one or several at once), pick them above and tap \"Use the modifiers above on their own\"; a single one can also be chosen from the keys below."))
            addView(
                rowOf(
                    *KeyCombo.MODIFIERS.map { (name, _) ->
                        button(name.lowercase().replaceFirstChar { it.uppercase() }, active = name in pickerMods) {
                            if (!pickerMods.add(name)) pickerMods.remove(name)
                            showKeyPicker(label, default, keepMods = true)
                        }
                    }.toTypedArray(),
                    filler = 3,
                ),
            )
            addView(
                rowOf(
                    button("Use the modifiers above on their own") {
                        // Shift, Ctrl and Alt together: the first one picked is the key, the rest go along as its modifiers.
                        val chosen = KeyCombo.MODIFIERS.filter { it.first in pickerMods }
                        if (chosen.isNotEmpty()) {
                            val keyMod = chosen.first()
                            PadSettings.setRemap(label, KeyCombo.encode(keyMod.second.name, chosen.drop(1).map { it.first }.toSet()))
                            afterPick()
                        }
                    },
                ),
            )
            val current = PadSettings.remapped(label)
            PICKER_KEYS.chunked(6).forEach { chunk ->
                addView(
                    rowOf(
                        *chunk.map { key ->
                            button(keyName(key.name), active = current != null && KeyCombo.keyName(current) == key.name) {
                                PadSettings.setRemap(label, KeyCombo.encode(key.name, pickerMods))
                                afterPick()
                            }
                        }.toTypedArray(),
                        filler = 6 - chunk.size,
                    ),
                )
            }
        }
    }

    /** A color square for the picker; null is the default gold. A white ring marks the current choice. */
    private fun swatch(color: Int?, selected: Boolean, onClick: () -> Unit): Button = Button(context).apply {
        text = if (color == null) "Default" else ""
        setAllCaps(false)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
        setTextColor(theme.text)
        typeface = theme.typeface
        minHeight = dp(36)
        minimumHeight = dp(36)
        setPadding(0, 0, 0, 0)
        // Same bevel as every other button; the color is the trim, and the current choice glows.
        background = theme.buttonBackground(density, 8f, active = false, emphasized = selected, accent = color)
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) }
        setOnClickListener {
            PadSettings.haptic(this)
            onClick()
        }
    }

    // Building blocks

    private fun dp(value: Int): Int = (value * density).toInt()

    private fun section(title: String, collapsible: Boolean = false, build: LinearLayout.() -> Unit) {
        val group = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = theme.groupBackground(density, strong = false)
            setPadding(dp(4), dp(4), dp(4), dp(4))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { setMargins(0, 0, 0, dp(6)) }
        }
        val header = TextView(context).apply {
            text = if (collapsible) "\u25B8  ${title.uppercase()}" else title.uppercase()
            setTextColor(theme.border)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, if (collapsible) 13f else 11f)
            typeface = theme.typeface
            setPadding(dp(8), dp(if (collapsible) 8 else 2), dp(8), dp(if (collapsible) 8 else 2))
        }
        group.addView(header)
        val body = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        group.addView(body)
        body.build()
        if (collapsible) {
            // Closed by default; tap the title to open or close.
            body.visibility = View.GONE
            header.setOnClickListener {
                val open = body.visibility != View.VISIBLE
                body.visibility = if (open) View.VISIBLE else View.GONE
                header.text = (if (open) "\u25BE  " else "\u25B8  ") + title.uppercase()
            }
        }
        content.addView(group)
    }

    private fun note(text: String) = TextView(context).apply {
        this.text = text
        setTextColor(theme.text)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        typeface = theme.typeface
        setPadding(dp(8), dp(2), dp(8), dp(2))
    }

    private fun label(text: String, widthDp: Int = 120) = TextView(context).apply {
        this.text = text
        setTextColor(theme.text)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        typeface = theme.typeface
        layoutParams = LinearLayout.LayoutParams(dp(widthDp), ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    private fun style(button: Button, active: Boolean) {
        button.background = theme.buttonBackground(density, 8f, active, muted = true)
        button.setTextColor(if (active) theme.textPressed else theme.text)
    }

    private fun button(text: String, active: Boolean = false, onClick: (Button) -> Unit): Button = Button(context).apply {
        this.text = text
        setAllCaps(false)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        typeface = theme.typeface
        minHeight = dp(36)
        minimumHeight = dp(36)
        setPadding(dp(6), dp(2), dp(6), dp(2))
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) }
        style(this, active)
        setOnClickListener {
            PadSettings.haptic(this)
            onClick(this)
        }
    }

    /** A row of equal-width views. [filler] adds empty cells so a short last row keeps the grid widths. */
    private fun rowOf(vararg views: View, filler: Int = 0): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        // Buttons whose labels run to two lines must not shift their neighbours: no baseline alignment, and every
        // button in a row takes the height of the tallest one.
        isBaselineAligned = false
        views.forEach { v ->
            (v.layoutParams as? LinearLayout.LayoutParams)?.takeIf { v is Button }?.height = ViewGroup.LayoutParams.MATCH_PARENT
            addView(v)
        }
        repeat(filler) {
            // Match-parent height like the buttons, or the row would shrink to this spacer's height.
            addView(View(context), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply { setMargins(dp(3), 0, dp(3), 0) })
        }
    }

    private fun toggleRow(items: List<Pair<String, String>>): LinearLayout = rowOf(
        *items.map { (text, key) ->
            button(text, active = PadSettings.bool(key)) { b ->
                val on = !PadSettings.bool(key)
                PadSettings.set(key, on)
                style(b, on)
            }
        }.toTypedArray(),
    )

    private fun cycleRow(title: String, key: String, options: List<String>): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(8), 0, 0, 0)
        addView(label(title))
        addView(
            button(options[PadSettings.int(key).coerceIn(0, options.lastIndex)]) { b ->
                val next = (PadSettings.int(key) + 1) % options.size
                PadSettings.set(key, next)
                b.text = options[next]
            },
        )
    }

    private fun sliderRow(title: String, key: String, min: Int, max: Int, format: (Int) -> String): LinearLayout =
        LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), 0, dp(8), 0)
            addView(label(title))
            val valueText = TextView(context).apply {
                setTextColor(theme.text)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                typeface = theme.typeface
                gravity = Gravity.END
                layoutParams = LinearLayout.LayoutParams(dp(56), ViewGroup.LayoutParams.WRAP_CONTENT)
            }
            val current = PadSettings.int(key).coerceIn(min, max)
            valueText.text = format(current)
            val bar = SeekBar(context).apply {
                this.max = max - min
                progress = current - min
                progressDrawable = theme.sliderTrack(density)
                thumb = theme.sliderThumb(density)
                splitTrack = false
                layoutParams = LinearLayout.LayoutParams(0, dp(40), 1f)
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(bar: SeekBar?, progress: Int, fromUser: Boolean) {
                        valueText.text = format(min + progress)
                        if (fromUser) PadSettings.set(key, min + progress)
                    }

                    override fun onStartTrackingTouch(bar: SeekBar?) {}
                    override fun onStopTrackingTouch(bar: SeekBar?) {}
                })
            }
            addView(bar)
            addView(valueText)
        }

    /** Picks the profile this game loads at launch (None keeps the pad as it is). */
    private fun launchProfileRow(): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(8), 0, 0, 0)
        val game = WowFlavor.current
        fun text(slot: Int) = if (slot == 0) "None" else "Profile $slot"
        addView(label("Loads at launch for ${game.label}", widthDp = 150))
        addView(
            button(text(PadSettings.launchProfile(game.name))) { b ->
                val next = (PadSettings.launchProfile(game.name) + 1) % (PadSettings.PROFILE_SLOTS + 1)
                PadSettings.setLaunchProfile(game.name, next)
                b.text = text(next)
            },
        )
    }

    private fun profileRow(slot: Int, status: TextView): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(8), 0, 0, 0)
        val name = label("", widthDp = 150)
        addView(name)
        lateinit var saveButton: Button
        // "Save" for an empty slot, "Overwrite" once a profile is stored there.
        fun refresh() {
            val used = PadSettings.hasProfile(slot)
            name.text = if (used) "Profile $slot (saved)" else "Profile $slot (empty)"
            saveButton.text = if (used) "Overwrite" else "Save"
        }
        saveButton = button("Save") {
            val replaced = PadSettings.hasProfile(slot)
            PadSettings.saveProfile(slot)
            status.text = if (replaced) "Profile $slot overwritten" else "Saved to profile $slot"
            refresh()
        }
        addView(saveButton)
        addView(
            button("Load") {
                if (PadSettings.loadProfile(slot)) showMain() else status.text = "Profile $slot is empty"
            },
        )
        refresh()
    }

    /** The layout file sits next to the game data, so it survives reinstalling the app. */
    private fun backupFile() = File(File(GamePath.load(context)), "WoWPad-backup.json")

    // Helpers

    private fun tenths(value: Int) = "${value / 10}.${value % 10}"

    /** A saved key or combo as shown on a button, e.g. "Shift+V". */
    private fun comboLabel(value: String): String =
        (KeyCombo.modNames(value).toList().sortedBy { n -> KeyCombo.MODIFIERS.indexOfFirst { it.first == n } }
            .map { it.lowercase().replaceFirstChar { c -> c.uppercase() } } + keyName(KeyCombo.keyName(value))).joinToString("+")

    private fun defaultValue(combo: KeyCombo): String =
        KeyCombo.encode(combo.key.name, combo.mods.mapNotNull { m -> KeyCombo.MODIFIERS.firstOrNull { it.second == m }?.first }.toSet())

    private fun keyName(enumName: String): String = when (val n = enumName.removePrefix("KEY_")) {
        "PRIOR" -> "PgUp"
        "NEXT" -> "PgDn"
        "BKSP" -> "Bksp"
        "BRACKET_LEFT" -> "["
        "BRACKET_RIGHT" -> "]"
        "SEMICOLON" -> ";"
        "APOSTROPHE" -> "'"
        "COMMA" -> ","
        "PERIOD" -> "."
        "SLASH" -> "/"
        "BACKSLASH" -> "\\"
        "GRAVE" -> "`"
        "MINUS" -> "-"
        "EQUAL" -> "="
        "SHIFT_L" -> "Shift"
        "CTRL_L" -> "Ctrl"
        "ALT_L" -> "Alt"
        else -> n.lowercase().replaceFirstChar { it.uppercase() }.takeIf { n.length > 1 } ?: n
    }

    private companion object {
        private const val MAX_NAME = Int.MAX_VALUE

        /** Trim colors offered per button; "Default" keeps the gold. */
        private val COLOR_CHOICES = listOf(
            "Red" to 0xFFE53935.toInt(),
            "Orange" to 0xFFFB8C00.toInt(),
            "Yellow" to 0xFFFDD835.toInt(),
            "Green" to 0xFF43A047.toInt(),
            "Blue" to 0xFF1E88E5.toInt(),
            "Purple" to 0xFF8E24AA.toInt(),
            "White" to 0xFFEEEEEE.toInt(),
        )

        val PICKER_KEYS: List<XKeycode> = buildList {
            // The modifier keys themselves come first: a button can hold Shift, Ctrl or Alt while it is pressed.
            val names = listOf("KEY_SHIFT_L", "KEY_CTRL_L", "KEY_ALT_L") + ('A'..'Z').map { "KEY_$it" } + (0..9).map { "KEY_$it" } + (1..12).map { "KEY_F$it" } +
                listOf(
                    "KEY_ESC", "KEY_TAB", "KEY_SPACE", "KEY_ENTER", "KEY_BKSP", "KEY_DEL", "KEY_INSERT", "KEY_HOME",
                    "KEY_END", "KEY_PRIOR", "KEY_NEXT", "KEY_UP", "KEY_DOWN", "KEY_LEFT", "KEY_RIGHT", "KEY_MINUS",
                    "KEY_EQUAL", "KEY_BRACKET_LEFT", "KEY_BRACKET_RIGHT", "KEY_SEMICOLON", "KEY_APOSTROPHE", "KEY_COMMA",
                    "KEY_PERIOD", "KEY_SLASH", "KEY_BACKSLASH", "KEY_GRAVE",
                )
            names.forEach { name -> runCatching { XKeycode.valueOf(name) }.getOrNull()?.let { add(it) } }
        }
    }
}
