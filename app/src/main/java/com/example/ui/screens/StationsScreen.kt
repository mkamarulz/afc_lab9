package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Train
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.components.StationCodePill
import com.example.ui.components.StatusBadge
import com.example.ui.state.MainUiState
import com.example.ui.theme.LocalTransitStatusColors
import com.example.ui.theme.MonoStyles

@Composable
fun StationsScreen(
    uiState: MainUiState,
    onQueryChange: (String) -> Unit,
    onSelectStation: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val statusColors = LocalTransitStatusColors.current

    val indexedStations = remember(uiState.stations, uiState.stationQuery) {
        val all = uiState.stations.mapIndexed { idx, station -> idx to station }
        val trimmed = uiState.stationQuery.trim()
        if (trimmed.isEmpty()) all
        else all.filter { (_, station) ->
            station.code.contains(trimmed, ignoreCase = true) ||
                station.name.contains(trimmed, ignoreCase = true)
        }
    }

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .padding(horizontal = 16.dp)
                .padding(top = 14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Operating Stations",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${uiState.stations.size} stops in line order • fare uses list position",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusBadge(
                    label = "${indexedStations.size} shown",
                    textColor = statusColors.info,
                    backgroundColor = statusColors.infoBg
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = uiState.stationQuery,
                onValueChange = onQueryChange,
                singleLine = true,
                placeholder = { Text("Search station code or name") },
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = null)
                },
                trailingIcon = {
                    if (uiState.stationQuery.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("stations_search_input")
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (indexedStations.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Train,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "No matching stations",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Try searching another code or station name.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(
                        items = indexedStations,
                        key = { (_, station) -> station.code }
                    ) { (index, station) ->
                        val isActive = station.code.equals(uiState.selectedStationCode, ignoreCase = true)
                        val isFirst = index == 0
                        val isLast = index == uiState.stations.lastIndex

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isActive) statusColors.pendingBg
                            else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                width = if (isActive) 1.5.dp else 1.dp,
                                color = if (isActive) statusColors.pending
                                else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelectStation(station.code) }
                                .testTag("station_item_${station.code}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 64.dp)
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                // Visual transit line spine indicator
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .width(20.dp)
                                        .height(44.dp)
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.fillMaxHeight()
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(3.dp)
                                                .weight(1f)
                                                .background(
                                                    if (isFirst) Color.Transparent
                                                    else statusColors.amberAccent
                                                )
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(if (isActive) 14.dp else 10.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (isActive) MaterialTheme.colorScheme.primary
                                                    else statusColors.amberAccent
                                                )
                                        )
                                        Box(
                                            modifier = Modifier
                                                .width(3.dp)
                                                .weight(1f)
                                                .background(
                                                    if (isLast) Color.Transparent
                                                    else statusColors.amberAccent
                                                )
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                Text(
                                    text = "#%02d".format(index + 1),
                                    style = MonoStyles.dataText,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.width(30.dp)
                                )

                                StationCodePill(code = station.code, isActive = isActive)

                                Spacer(modifier = Modifier.width(12.dp))

                                Text(
                                    text = station.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )

                                if (isActive) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Active device station",
                                        tint = statusColors.pending,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    }

                    item(key = "stations_footer") {
                        Text(
                            text = "Note: Station codes contain intentional numbering gaps matching the teaching demo dataset. Distance-based demo fares count list positions (#01–#36), never numeric code differences.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp, start = 4.dp, end = 4.dp)
                        )
                    }
                }
            }
        }
    }
}
