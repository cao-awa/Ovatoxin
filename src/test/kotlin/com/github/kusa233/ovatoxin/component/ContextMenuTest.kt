package com.github.kusa233.ovatoxin.component

import com.github.kusa233.ovatoxin.layout.px
import com.github.kusa233.ovatoxin.widget.action.Button
import com.github.kusa233.ovatoxin.widget.container.Div
import com.github.kusa233.ovatoxin.widget.container.FlexBox
import com.github.kusa233.ovatoxin.widget.input.TextField
import com.github.kusa233.ovatoxin.widget.text.Label
import com.github.kusa233.ovatoxin.widget.text.Link
import com.github.kusa233.ovatoxin.widget.text.TextArea
import com.github.kusa233.ovatoxin.window.Frame
import javafx.scene.Group
import javafx.scene.Node
import javafx.scene.paint.Color
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class ContextMenuTest {

    /** A component with a plain node, so the handler can be inspected without a toolkit. */
    private class Probe : Component<Probe>() {
        override fun buildNode(): Node = Group()
    }

    @Test
    fun `all component kinds can declare a menu`() {
        val targets = listOf<Component<*>>(
            Button(),
            FlexBox(),
            Div(),
            TextField(),
            TextArea(),
            Label(),
            Link(),
        )

        for (target in targets) {
            val result = target.menu {
                draw(Button("Item")) { }
            }

            assertSame(target, result)
            assertTrue(target.hasMenu)
            assertTrue(target.menuSurface!!.children.single() is Button)
        }
    }

    @Test
    fun `a menu is a styled flex box and builds no nodes until shown`() {
        val button = Button()

        button.menu {
            draw(Button("Item")) { }
        }

        val surface = button.menuSurface!!
        assertSame(button.menuSurface, surface)
        assertEquals(6.px, surface.layoutSpec.hPadding)
        assertEquals(6.px, surface.layoutSpec.vPadding)
        assertEquals(2.px, surface.gap)
        assertEquals(8.px, surface.styleSpec.corner)
        assertEquals(1.px, surface.styleSpec.border.size)
        assertEquals(Color.web("#d0d5dd"), surface.styleSpec.border.color)
        assertEquals(Color.WHITE, surface.styleSpec.background.color)
        assertFalse(surface.isNodeCreated)
        assertFalse(button.isNodeCreated)
    }

    @Test
    fun `a menu item keeps its click handler`() {
        val button = Button()
        var clicks = 0

        button.menu {
            draw(Button("Option 1")) { item ->
                item.onClick { clicks++ }
            }
        }

        (button.menuSurface!!.children.single() as Button).performClick()

        assertEquals(1, clicks)
    }

    @Test
    fun `a menu can nest another flex box`() {
        val button = Button()

        button.menu {
            draw(FlexBox()) { row ->
                row.layout {
                    draw(TextField("Option 3")) { }
                }
            }
        }

        val row = button.menuSurface!!.children.single() as FlexBox
        assertTrue(row.children.single() is TextField)
    }

    @Test
    fun `declaring a menu again replaces the previous one`() {
        val button = Button()
        button.menu { draw(Button("One")) { } }
        val previous = button.menuSurface

        button.menu { draw(Button("Two")) { } }

        assertNotSame(previous, button.menuSurface)
        assertEquals("Two", (button.menuSurface!!.children.single() as Button).text)
    }

    @Test
    fun `reset drops the menu`() {
        val button = Button()
        button.menu { draw(Button("Item")) { } }

        button.reset()

        assertFalse(button.hasMenu)
        assertNull(button.menuSurface)
    }

    @Test
    fun `removal drops the menu`() {
        val frame = Frame()
        val button = Button()
        frame.layout {
            draw(button) {
                it.menu { draw(Button("Item")) { } }
            }
        }

        frame.remove(button)

        assertFalse(button.hasMenu)
        assertNull(button.menuSurface)
    }

    @Test
    fun `a component without a menu leaves the context menu property alone`() {
        val component = Probe()
        val node = component.node
        assertNull(node.onContextMenuRequested)

        component.menu { draw(Button("Item")) { } }
        assertNotNull(node.onContextMenuRequested)

        component.reset()
        assertNull(node.onContextMenuRequested)
    }

    @Test
    fun `a menu declared after the node was built installs the handler`() {
        val component = Probe()
        val node = component.node

        component.menu { draw(Button("Item")) { } }

        assertNotNull(node.onContextMenuRequested)
        assertTrue(component.hasMenu)
    }

    @Test
    fun `show on an unrendered component is a no-op`() {
        val button = Button()
        button.menu { draw(Button("Item")) { } }

        button.showMenu()
        button.showMenu(10.0, 10.0)
        button.hideMenu()

        assertFalse(button.isMenuShowing)
        assertTrue(button.hasMenu)
    }
}
