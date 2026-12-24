package com.upscayl.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.upscayl.android.ui.UpscaylViewModel
import com.upscayl.android.ui.screens.BatchUpscaleScreen
import com.upscayl.android.ui.screens.SettingsScreen
import com.upscayl.android.ui.screens.SingleUpscaleScreen
import com.upscayl.android.ui.theme.UpscaylTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            UpscaylTheme {
                UpscaylApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpscaylApp(viewModel: UpscaylViewModel = viewModel()) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val settings by viewModel.settings.collectAsState()
    val singleState by viewModel.singleState.collectAsState()
    val batchState by viewModel.batchState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.upscayl_logo),
                            contentDescription = "Upscayl",
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                        Text(
                            text = "Upscayl",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null) },
                    label = { Text("Upscale") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Rounded.Collections, contentDescription = null) },
                    label = { Text("Batch") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Rounded.Tune, contentDescription = null) },
                    label = { Text("Settings") }
                )
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            when (selectedTab) {
                0 -> SingleUpscaleScreen(
                    state = singleState,
                    settings = settings,
                    onPickImage = viewModel::selectSingleImage,
                    onSelectScale = viewModel::setScaleFactor,
                    onToggleDoubleUpscale = viewModel::setDoubleUpscale,
                    onStartUpscale = viewModel::startSingleUpscale,
                    onCancelUpscale = viewModel::cancelSingleUpscale,
                    onSaveImage = viewModel::saveSingleUpscaled,
                    onOpenModels = { selectedTab = 2 }
                )
                1 -> BatchUpscaleScreen(
                    state = batchState,
                    settings = settings,
                    onAddImages = viewModel::addBatchImages,
                    onRemoveItem = viewModel::removeBatchItem,
                    onClearQueue = viewModel::clearBatchQueue,
                    onStartBatch = viewModel::startBatchUpscale,
                    onCancelBatch = viewModel::cancelBatchUpscale
                )
                2 -> SettingsScreen(
                    settings = settings,
                    engineName = viewModel.engineName,
                    onSelectModel = viewModel::selectModel,
                    onSelectScale = viewModel::setScaleFactor,
                    onToggleDoubleUpscale = viewModel::setDoubleUpscale,
                    onSelectFormat = viewModel::setOutputFormat,
                    onQualityChange = viewModel::setCompressionQuality,
                    onCustomWidthChange = viewModel::setCustomWidth,
                    onTileSizeChange = viewModel::setTileSize,
                    onToggleTta = viewModel::setTtaMode
                )
            }
        }
    }
}
