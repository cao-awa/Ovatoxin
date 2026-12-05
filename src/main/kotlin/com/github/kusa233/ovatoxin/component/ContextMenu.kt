package com.github.kusa233.ovatoxin.component

import com.github.kusa233.ovatoxin.layout.Percent
import com.github.kusa233.ovatoxin.layout.px
import com.github.kusa233.ovatoxin.runtime.Fx
import com.github.kusa233.ovatoxin.widget.container.FlexBox
import javafx.application.Platform
import javafx.event.EventHandler
import javafx.scene.Node
import javafx.scene.Scene
import javafx.scene.input.MouseButton
import javafx.scene.input.MouseEvent
import javafx.scene.layout.Pane
import javafx.scene.layout.Region
import javafx.scene.paint.Color
import javafx.stage.Popup

/**
 * The surface a context menu is drawn into.
 *
 * It is a [FlexBox] in every other respect, but it flows its children *down* the box instead of
 * wrapping them across it, and reports the height of that whole column as its preferred height.
 * A plain flex box has no width of its own before it is shown, so without this override every
 * menu item would be put on the same line.
 */
internal class MenuSurface : FlexBox() {

    init {
        applyDefaults()
    }

    override fun reset() {
        super.reset()
        applyDefaults()
    }

    private fun applyDefaults() {
        this.gap = GAP.px
        this.layoutSpec.hPadding = PADDING.px
        this.layoutSpec.vPadding = PADDING.px
        this.styleSpec.background { color = FILL }
        this.styleSpec.border {
            size = 1.px
            color = BORDER
        }
        this.styleSpec.corner = CORNER.px
    }

    override fun buildNode(): Node = MenuPane()

    override fun beginPass(box: ContentBox, targets: List<Component<*>>) {
        // A menu item fills the width of the panel. The declared width is only replaced when the
        // item did not ask for one; a percentage width keeps its own meaning.
        this.stretched.clear()
        if (box.width > 0.0) {
            for (child in children) {
                if (child.layoutSpec.width == null) {
                    child.layoutSpec.width = box.width.px
                    this.stretched += child
                }
            }
        }

        val gap = this.gap.resolve(box.height, this.resolvedFontSize)
        val result = LinkedHashMap<Component<*>, Slot>(children.size)
        var y = box.offsetY
        for (child in children) {
            val width = child.layoutSpec.width?.resolve(box.width, child.resolvedFontSize)
                ?: preferredWidth(child)
            val height = child.layoutSpec.height?.resolve(box.height, child.resolvedFontSize)
                ?: preferredHeight(child, width)
            result[child] = Slot(box.offsetX, y, height)
            y += height + gap
        }
        this.slots = result
    }

    override fun slotFor(child: Component<*>, box: ContentBox): Slot =
        this.slots[child] ?: Slot(box.offsetX, box.offsetY)

    private var slots: Map<Component<*>, Slot> = emptyMap()

    /**
     * Children whose width this pass stretched to the panel width.
     *
     * The stretch is a property of the layout, not of the item, so it is undone once the children
     * have been placed: the item keeps reporting its natural width, and the next pass can adapt to
     * a longer or shorter caption.
     */
    private val stretched = mutableListOf<Component<*>>()

    override fun afterGeometry(host: Pane, box: ContentBox) {
        for (child in this.stretched) {
            child.layoutSpec.width = null
        }
        this.stretched.clear()
        super.afterGeometry(host, box)
    }

    private inner class MenuPane : Pane() {

        init {
            isPickOnBounds = true
        }

        override fun computePrefWidth(height: Double): Double = contentWidth()

        override fun computePrefHeight(width: Double): Double =
            contentHeight(if (width > 0.0) width else contentWidth())

        override fun computeMinWidth(height: Double): Double = computePrefWidth(height)

        override fun computeMinHeight(width: Double): Double = computePrefHeight(width)
    }

    private fun contentWidth(): Double {
        val inset = this.layoutSpec.hPadding.resolve(0.0, this.resolvedFontSize)
        if (children.isEmpty()) return inset * 2.0
        // The items are stacked, so the panel is as wide as its widest item, not as wide as all
        // of them together. The vertical gap does not contribute to the width at all.
        val widest = children.maxOf { child ->
            val declared = child.layoutSpec.width
            if (declared != null && declared !is Percent) {
                declared.resolve(0.0, child.resolvedFontSize)
            } else {
                preferredWidth(child)
            }
        }
        return inset * 2.0 + widest
    }

    private fun contentHeight(width: Double): Double {
        val insetX = this.layoutSpec.hPadding.resolve(width, this.resolvedFontSize)
        val contentWidth = (width - insetX * 2.0).coerceAtLeast(0.0)
        val insetY = this.layoutSpec.vPadding.resolve(0.0, this.resolvedFontSize)
        if (children.isEmpty()) return insetY * 2.0
        val gap = this.gap.resolve(0.0, this.resolvedFontSize)
        var total = insetY * 2.0 + gap * (children.size - 1)
        for (child in children) {
            total += preferredHeight(child, contentWidth)
        }
        return total
    }

    private fun preferredWidth(child: Component<*>): Double {
        val declared = child.layoutSpec.width
        if (declared != null && declared !is Percent) {
            return declared.resolve(0.0, child.resolvedFontSize)
        }
        val node = child.node
        if (node is Region) {
            if (node.scene != null) node.applyCss()
            return node.prefWidth(-1.0)
        }
        return node.layoutBounds.width
    }

    private fun preferredHeight(child: Component<*>, width: Double): Double {
        val declared = child.layoutSpec.height
        if (declared != null && declared !is Percent) {
            return declared.resolve(0.0, child.resolvedFontSize)
        }
        val node = child.node
        if (node is Region) {
            if (node.scene != null) node.applyCss()
            return node.prefHeight(width)
        }
        return node.layoutBounds.height
    }

    private companion object {
        const val PADDING: Double = 6.0
        const val GAP: Double = 2.0
        const val CORNER: Double = 8.0
        val FILL: Color = Color.WHITE
        val BORDER: Color = Color.web("#d0d5dd")
    }
}

/**
 * Owns the JavaFX popup of one [Component.menu] declaration.
 *
 * The surface is built eagerly, but no JavaFX node is created until the popup is shown for the
 * first time. That keeps a menu unit-testable without a running toolkit and lets the same menu be
 * opened again after it was hidden.
 */
internal class MenuHost(content: SurfaceScope<FlexBox>.() -> Unit) {

    val surface: FlexBox = MenuSurface().apply { layout { content() } }

    private var popup: Popup? = null

    /**
     * The scene the popup is currently shown in, and the filter that closes it on a click there.
     *
     * JavaFX's own auto-hide deliberately ignores clicks on the popup's owner node, so a left click
     * on the component that owns the menu would leave the menu open. The filter closes it for every
     * press in the owner scene; presses inside the popup arrive in the popup's own scene and are
     * therefore not seen here.
     */
    private var ownerScene: Scene? = null
    private var ownerPressFilter: EventHandler<MouseEvent>? = null

    val isShowing: Boolean get() = this.popup?.isShowing == true

    fun show(anchor: Node?, screenX: Double, screenY: Double) {
        Fx.runOnFxThread {
            val targetAnchor = anchor ?: return@runOnFxThread
            if (targetAnchor.scene == null) return@runOnFxThread
            val target = this.popup ?: createPopup()
            target.show(targetAnchor, screenX, screenY)
            if (target.isShowing) attachOwnerPressFilter(targetAnchor)
        }
    }

    private fun createPopup(): Popup {
        val created = Popup()
        created.isAutoHide = true
        created.isHideOnEscape = true
        created.isAutoFix = true
        created.content += this.surface.node
        created.content.single().addEventFilter(MouseEvent.MOUSE_CLICKED) { event ->
            if (event.button == MouseButton.PRIMARY) {
                // Hide after the click was dispatched, so the item still runs its own handler.
                Platform.runLater { created.hide() }
            }
        }
        created.setOnHidden { detachOwnerPressFilter() }
        this.popup = created
        return created
    }

    private fun attachOwnerPressFilter(anchor: Node) {
        val scene = anchor.scene ?: return
        if (this.ownerScene === scene) return
        detachOwnerPressFilter()
        val filter = EventHandler<MouseEvent> { hide() }
        scene.addEventFilter(MouseEvent.MOUSE_PRESSED, filter)
        this.ownerScene = scene
        this.ownerPressFilter = filter
    }

    private fun detachOwnerPressFilter() {
        val scene = this.ownerScene ?: return
        val filter = this.ownerPressFilter ?: return
        scene.removeEventFilter(MouseEvent.MOUSE_PRESSED, filter)
        this.ownerScene = null
        this.ownerPressFilter = null
    }

    fun hide() {
        val target = this.popup ?: return
        Fx.dispatchToFxThread { target.hide() }
    }

    fun dispose() {
        val target = this.popup ?: return
        this.popup = null
        Fx.dispatchToFxThread {
            detachOwnerPressFilter()
            target.hide()
            target.content.clear()
        }
    }
}
