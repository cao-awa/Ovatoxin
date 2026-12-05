# Ovatoxin v1.0.0-rc7

**Release date:** 2026-12-06  (UTC+9)

**Status:** Release candidate

**License:** MIT

This release adds right-click context menus.

## Context menus

* `Button`, `FlexBox`, `Div`, `TextField`, `TextArea`, `Label`, and `Link` now accept a context menu through
  `menu { ... }`. The menu opens on a right-click and is laid out on top of `FlexBox`, stacked vertically:

  ```kotlin
  draw(TextField()) { input ->
      input.menu {
          draw(Button("Option 1")) { item -> item.onClick { println("First") } }
          draw(Button("Option 2")) { item -> item.onClick { println("Second") } }
          draw(FlexBox()) { row ->
              row.layout { draw(TextField("Option 3")) { } }
          }
      }
  }
  ```

* Menu items are ordinary components declared with `draw`, so they keep their own click handlers, state, and styling. A
  primary click inside the menu runs the item and then dismisses the popup; clicking outside or pressing `Escape` also
  dismisses it.
* The popup is created lazily on the JavaFX thread. `showMenu()`, `showMenu(x, y)`, `hideMenu()`, `isMenuShowing`, and
  `menuSurface` are available for triggering it from code and for inspection.
* A menu is part of the draw pass like every other component value, so drawing the component again rebuilds it and
  `reset()` or removal from the container drops it.
