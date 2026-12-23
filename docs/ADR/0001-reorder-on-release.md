# ADR 0001: Reorder on release, not while dragging

Date: 2026-12-23. Status: accepted.

## Context

Pinned and dock apps need drag-and-drop reordering. The usual approach reorders the list while
the finger moves. In Compose that recomposes the tile that owns the gesture; across separate
rows it is destroyed and recreated, which cancels the drag.

## Decision

The saved order does not change during a drag. The dragged tile follows the finger with a layer
translation, and the other tiles slide to the slot they would occupy, worked out by
`Reorder.previewIndex`. The new order is written once, on release (`DragReorder.finish`).

Dragging stays inside one zone (pinned rows or dock).

## Consequences

- The gesture cannot be cancelled by its own side effects, and the arithmetic is unit tested.
- Tiles snap to their new slots on release instead of animating the last few pixels.
- Moving an app between dock and pinned rows still goes through the long-press menu.
