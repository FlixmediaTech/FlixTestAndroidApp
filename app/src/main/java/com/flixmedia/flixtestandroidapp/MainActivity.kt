package com.flixmedia.flixtestandroidapp

import android.R
import com.flixmedia.flixmediasdk.FlixMedia
import com.flixmedia.flixmediasdk.models.ProductRequestParameters
import com.flixmedia.flixmediasdk.WebViewConfiguration
import com.flixmedia.flixmediasdk.webview.WebViewState
import com.flixmedia.flixmediasdk.webview.FlixWebViewLogger
import com.flixmedia.flixmediasdk.webview.FlixWebView

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.layout.*
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import kotlinx.coroutines.launch


class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            HtmlScreen(modifier = Modifier.fillMaxSize())
        }
    }
}

@Composable
fun HtmlScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var webViewHeightPx by remember { mutableIntStateOf(0) }
    val flixLogger = FlixWebViewLogger()

    // webview state (Loading / Loaded / Error)
    var webViewState by remember { mutableStateOf<WebViewState?>(null) }

    // trigger for retry
    var reloadTrigger by remember { mutableIntStateOf(0) }

    val scrollState = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()
    var columnTopOnScreen by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            FlixMedia.initialize(
                context = context,
                username = "username",
                password = "password"
            )
        }
    }

    val configuration = remember {
        val params = ProductRequestParameters(
            mpn = "",
            ean = "",
            distId = "",
            isoCode = "",
            flIsoCode = "",
            brand = "",
            title = "",
            price = "",
            currency = "",
        )
        WebViewConfiguration(
            params = params,
            baseURL = "https://www.example.com"
        )
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        bottomBar = {
            Surface {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Button(
                        onClick = {
                            flixLogger.callLogFromAppSync("cartButtonTapped")
                            Toast.makeText(context, "Added to cart", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        Text(text = "Add to cart")
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .verticalScroll(scrollState)
                .onGloballyPositioned { coords ->
                    val pos = coords.positionInWindow()
                    columnTopOnScreen = pos.y.toInt()
                }
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_menu_gallery),
                    contentDescription = "Product placeholder",
                    modifier = Modifier
                        .size(80.dp)
                )

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = configuration.params.title.ifEmpty { "Product Name" },
                        style = MaterialTheme.typography.titleMedium,
                        fontSize = 18.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${configuration.params.price} ${configuration.params.currency}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(webViewHeightPx.dp)
            ) {
                key(reloadTrigger) {
                    FlixWebView(
                        configuration = configuration,
                        modifier = Modifier
                            .fillMaxSize(),
                        logger = flixLogger,
                        onHeightChange = { newHeightPx ->
                            webViewHeightPx = newHeightPx
                        },
                        onStateChange = { state ->
                            webViewState = state
                        },
                        onRequestScroll = { absoluteYpx, animated ->
                            coroutineScope.launch {
                                val targetOffset = (absoluteYpx - columnTopOnScreen).coerceAtLeast(0)
                                try {
                                    if (animated) {
                                        scrollState.animateScrollTo(targetOffset)
                                    } else {
                                        scrollState.scrollTo(targetOffset)
                                    }
                                } catch (_: Throwable) { /* ignore */ }
                            }
                        }
                    )
                }

                if (webViewState is WebViewState.Loading) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(color = Color.Black.copy(alpha = 0.3f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(48.dp))
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(text = "Loading...", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            } // Box WebView
            // Error overlay
            val error = (webViewState as? WebViewState.Error)?.throwable
            if (webViewState is WebViewState.Error) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(color = Color.White),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = "Error",
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Something went wrong",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = error?.localizedMessage ?: "Unknown error",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(horizontal = 8.dp),
                            maxLines = 3
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Row {
                            Button(onClick = {
                                reloadTrigger++
                            }) {
                                Text(text = "Retry")
                            }
                        }
                    }
                }
            }
        } // Column
    } // Scaffold
}