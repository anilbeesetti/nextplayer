package dev.anilbeesetti.nextplayer.feature.videopicker.composables

import dev.anilbeesetti.nextplayer.core.ui.components.DragSelection
import dev.anilbeesetti.nextplayer.feature.videopicker.state.SelectionItem
import dev.anilbeesetti.nextplayer.feature.videopicker.state.SelectionManager

class MediaDragSelection(items: () -> List<SelectionItem>, selection: SelectionManager) :
    DragSelection<SelectionItem, String>(
        items = items,
        keyOf = SelectionItem::id,
        selected = { selection.selectionItems },
        onSelectionChange = selection::setDragSelection,
    )
