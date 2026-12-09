package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.components.ScgpTopBar
import com.example.ui.components.SettingsModal
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.BrowseScreen
import com.example.ui.screens.DetailReportScreen
import com.example.ui.screens.EditReportScreen
import com.example.ui.screens.SparePartsScreen
import com.example.ui.theme.IndustrialSlate200
import com.example.ui.theme.IndustrialSlate600
import com.example.ui.theme.IndustrialSlate900
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.ScgpBlue
import com.example.ui.theme.ScgpRed
import com.example.ui.viewmodel.AppScreen
import com.example.ui.viewmodel.ReportViewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                MainAppContent()
            }
        }
    }
}

@Composable
fun MainAppContent(viewModel: ReportViewModel = viewModel()) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val currentScreen by viewModel.currentScreen.collectAsState()
    val snackbarMsg by viewModel.snackbarMessage.collectAsState()
    val gasUrl by viewModel.gasUrl.collectAsState()
    val isSyncing by viewModel.isSyncing.collectAsState()
    val rawSpareParts by viewModel.rawSpareParts.collectAsState()
    val lowStockCount = remember(rawSpareParts) { rawSpareParts.count { it.quantity < 2 } }

    var showSettingsModal by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(snackbarMsg) {
        snackbarMsg?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearSnackbar()
        }
    }

    // Handle back button behavior
    BackHandler(enabled = currentScreen != AppScreen.BROWSE) {
        viewModel.navigateTo(AppScreen.BROWSE)
    }

    // Export CSV handler
    fun onExportCsv() {
        coroutineScope.launch {
            try {
                val csvFile = viewModel.exportCsv()
                val uri: Uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    csvFile
                )
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/csv"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, "Technician_Report_TCKK.csv")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(intent, "ส่งออกรายงาน Excel/CSV"))
            } catch (e: Exception) {
                viewModel.showSnackbar("เกิดข้อผิดพลาดในการส่งออก CSV: ${e.message}")
            }
        }
    }

    Scaffold(
        topBar = {
            ScgpTopBar(
                onRefresh = { viewModel.syncFromGoogleSheets() },
                onOpenSettings = { showSettingsModal = true },
                isSyncing = isSyncing
            )
        },
        bottomBar = {
            BottomNavigationMenu(
                currentScreen = currentScreen,
                lowStockCount = lowStockCount,
                onSelectScreen = { screen ->
                    if (screen == AppScreen.CREATE_EDIT) {
                        viewModel.openCreate()
                    } else {
                        viewModel.navigateTo(screen)
                    }
                }
            )
        },
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = IndustrialSlate900,
                    contentColor = Color.White,
                    shape = RoundedCornerShape(12.dp)
                )
            }
        },
        modifier = Modifier.fillMaxSize()
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            AnimatedContent(
                targetState = currentScreen,
                transitionSpec = {
                    (fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
                        slideInHorizontally { width -> if (targetState.ordinal > initialState.ordinal) width / 4 else -width / 4 })
                        .togetherWith(
                            fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
                                slideOutHorizontally { width -> if (targetState.ordinal > initialState.ordinal) -width / 4 else width / 4 }
                        )
                },
                label = "screen_transition"
            ) { screen ->
                when (screen) {
                    AppScreen.BROWSE -> {
                        BrowseScreen(
                            viewModel = viewModel,
                            onExportCsv = { onExportCsv() }
                        )
                    }
                    AppScreen.CREATE_EDIT -> {
                        EditReportScreen(viewModel = viewModel)
                    }
                    AppScreen.DETAIL -> {
                        DetailReportScreen(viewModel = viewModel)
                    }
                    AppScreen.SPARE_PARTS -> {
                        SparePartsScreen(viewModel = viewModel)
                    }
                    AppScreen.ANALYTICS -> {
                        AnalyticsScreen(viewModel = viewModel)
                    }
                }
            }
        }
    }

    if (showSettingsModal) {
        SettingsModal(
            currentUrl = gasUrl,
            onSaveUrl = { viewModel.saveGasUrl(it) },
            onTestConnection = { url, onResult -> viewModel.testGasConnection(url, onResult) },
            onDismiss = { showSettingsModal = false }
        )
    }
}

@Composable
fun BottomNavigationMenu(
    currentScreen: AppScreen,
    lowStockCount: Int,
    onSelectScreen: (AppScreen) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color.White,
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars),
        shadowElevation = 8.dp,
        border = androidx.compose.foundation.BorderStroke(0.5.dp, IndustrialSlate200)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BottomNavItem(
                title = "รายการใบงาน",
                icon = Icons.Default.ListAlt,
                isSelected = currentScreen == AppScreen.BROWSE || currentScreen == AppScreen.DETAIL,
                onClick = { onSelectScreen(AppScreen.BROWSE) },
                testTag = "nav_browse",
                modifier = Modifier.weight(1f)
            )

            BottomNavItem(
                title = "สร้างใบงาน",
                icon = Icons.Default.AddCircle,
                isSelected = currentScreen == AppScreen.CREATE_EDIT,
                onClick = { onSelectScreen(AppScreen.CREATE_EDIT) },
                testTag = "nav_create",
                modifier = Modifier.weight(1f)
            )

            BottomNavItem(
                title = "สต๊อกอะไหล่",
                icon = Icons.Default.Inventory2,
                isSelected = currentScreen == AppScreen.SPARE_PARTS,
                badgeCount = lowStockCount,
                onClick = { onSelectScreen(AppScreen.SPARE_PARTS) },
                testTag = "nav_spare_parts",
                modifier = Modifier.weight(1f)
            )

            BottomNavItem(
                title = "สถิติ KPI",
                icon = Icons.Default.BarChart,
                isSelected = currentScreen == AppScreen.ANALYTICS,
                onClick = { onSelectScreen(AppScreen.ANALYTICS) },
                testTag = "nav_analytics",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun BottomNavItem(
    title: String,
    icon: ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    badgeCount: Int = 0
) {
    val pillBg by animateColorAsState(
        targetValue = if (isSelected) Color(0xFFEFF6FF) else Color.Transparent,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "pill_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (isSelected) ScgpBlue else IndustrialSlate600,
        label = "pill_color"
    )

    Surface(
        color = pillBg,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .padding(horizontal = 2.dp)
            .clickable { onClick() }
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(contentAlignment = Alignment.TopEnd) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = contentColor,
                    modifier = Modifier
                        .padding(horizontal = 6.dp)
                        .size(21.dp)
                )
                if (badgeCount > 0) {
                    Box(
                        modifier = Modifier
                            .size(15.dp)
                            .background(ScgpRed, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = badgeCount.toString(),
                            color = Color.White,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = title,
                fontSize = 10.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = contentColor,
                maxLines = 1
            )
        }
    }
}
