@file:OptIn(ExperimentalLayoutApi::class)

package ke.co.afyareport.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ke.co.afyareport.domain.mohNumber
import ke.co.afyareport.ui.theme.FilterChip
import ke.co.afyareport.ui.theme.SectionHeader

private enum class Arrange { PURPOSE, MOH }

/**
 * Lists registers or reports either grouped by purpose or as one list sorted by MOH number.
 * With two or more purposes, a second row of chips narrows the list to one purpose.
 */
@Composable
fun <T> CatalogView(
    items: List<T>,
    purposeOf: (T) -> String,
    mohOf: (T) -> String,
    modifier: Modifier = Modifier,
    itemContent: @Composable (T) -> Unit
) {
    var mode by rememberSaveable { mutableStateOf(Arrange.PURPOSE) }
    var only by rememberSaveable { mutableStateOf<String?>(null) }
    val purposes = items.map(purposeOf).distinct()
    val chosen = only?.takeIf { it in purposes }
    val visible = items.filter { chosen == null || purposeOf(it) == chosen }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = mode == Arrange.PURPOSE, onClick = { mode = Arrange.PURPOSE }, label = { Text("By purpose") })
            FilterChip(selected = mode == Arrange.MOH, onClick = { mode = Arrange.MOH }, label = { Text("By MOH number") })
        }
        if (purposes.size > 1) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = chosen == null, onClick = { only = null }, label = { Text("All purposes") })
                purposes.forEach { p ->
                    FilterChip(selected = chosen == p, onClick = { only = p }, label = { Text(p) })
                }
            }
        }
        if (mode == Arrange.PURPOSE) {
            purposes.filter { chosen == null || it == chosen }.forEach { p ->
                SectionHeader(p)
                visible.filter { purposeOf(it) == p }.sortedBy { mohNumber(mohOf(it)) }.forEach { itemContent(it) }
            }
        } else {
            visible.sortedBy { mohNumber(mohOf(it)) }.forEach { itemContent(it) }
        }
    }
}
