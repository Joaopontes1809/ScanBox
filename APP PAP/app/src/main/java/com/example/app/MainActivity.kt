package com.example.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.app.ui.screens.*
import com.example.app.ui.theme.AppTheme
import com.example.app.viewmodel.AddressViewModel
import com.example.app.viewmodel.AddressViewModelFactory

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AppTheme { MainScreen() }
        }
    }
}

sealed class Screen(val route: String, val title: String, val icon: ImageVector) {
    object Map : Screen("map", "Mapa", Icons.Default.Map)
    object Extractor : Screen("extractor", "Extrair", Icons.Default.Add)
    object Addresses : Screen("addresses", "Endereços", Icons.Default.List)
    object Statistics : Screen("statistics", "Estatísticas", Icons.Default.Analytics)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen() {
    val context = androidx.compose.ui.platform.LocalContext.current

    val viewModel: AddressViewModel = viewModel(
        factory = AddressViewModelFactory(context)
    )

    val addresses by viewModel.addresses.collectAsState()

    var selectedIndex by rememberSaveable { mutableIntStateOf(0) }

    val screens = listOf(
        Screen.Map,
        Screen.Extractor,
        Screen.Addresses,
        Screen.Statistics
    )

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Gestor de Entregas",
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary
                ),
                actions = {
                    if (addresses.isNotEmpty()) {
                        IconButton(onClick = { viewModel.clearAddresses() }) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Limpar todos",
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 8.dp
            ) {
                screens.forEachIndexed { index, screen ->
                    val selected = selectedIndex == index

                    NavigationBarItem(
                        selected = selected,
                        onClick = { selectedIndex = index },
                        icon = {
                            BadgedBox(
                                badge = {
                                    if (screen == Screen.Addresses && addresses.isNotEmpty()) {
                                        Badge(containerColor = MaterialTheme.colorScheme.error) {
                                            Text(addresses.size.toString())
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = screen.icon,
                                    contentDescription = screen.title,
                                    modifier = Modifier.size(if (selected) 28.dp else 24.dp)
                                )
                            }
                        },
                        label = {
                            Text(
                                text = screen.title,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    )
                }
            }
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            AnimatedContent(
                targetState = selectedIndex,
                transitionSpec = {
                    fadeIn(animationSpec = tween(300)) +
                            slideInHorizontally(
                                initialOffsetX = { if (targetState > initialState) 1000 else -1000 },
                                animationSpec = tween(300)
                            ) togetherWith
                            fadeOut(animationSpec = tween(300)) +
                            slideOutHorizontally(
                                targetOffsetX = { if (targetState > initialState) -1000 else 1000 },
                                animationSpec = tween(300)
                            )
                },
                label = "screen_transition"
            ) { index ->
                when (screens[index]) {
                    Screen.Map -> MapScreen(viewModel = viewModel)
                    Screen.Extractor -> PDFExtractorScreen(viewModel = viewModel)
                    Screen.Addresses -> AddressListScreen(viewModel = viewModel)
                    Screen.Statistics -> StatisticsScreenFinal(viewModel = viewModel)
                }
            }
        }
    }
}