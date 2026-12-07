package com.flixmedia.flixtestandroidapp

import android.R
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flixmedia.flixmediasdk.FlixMedia
import com.flixmedia.flixmediasdk.WebViewConfiguration
import com.flixmedia.flixmediasdk.models.ProductRequestParameters
import com.flixmedia.flixmediasdk.webview.FlixWebView
import com.flixmedia.flixmediasdk.webview.FlixWebViewLogger
import com.flixmedia.flixmediasdk.webview.WebViewState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            HtmlScreen(modifier = Modifier.fillMaxSize())
        }
    }
}

/** Builds the SDK configuration for a product, with Show More (compact mode) enabled. */
private fun buildConfiguration(
    mpn: String,
    ean: String,
    distId: String,
    isoCode: String
): WebViewConfiguration {
    val params = ProductRequestParameters(
        mpn = mpn,
        ean = ean,
        distId = distId,
        isoCode = isoCode,
        flIsoCode = isoCode,
        brand = "",
        title = "",
        price = "",
        currency = "",
    )
    return WebViewConfiguration(
        params = params,
        baseURL = "https://www.example.com",
        // "compact" crops the content and adds a Show More button (SDK 1.0.10+).
        contentMode = "compact",
        flixConfig = mapOf(
            "showMore" to mapOf(
                "maxHeight" to 800,
                "buttonStyle" to "text",
                "buttonText" to "Show More",
                "buttonTextExpanded" to "Show Less",
                "gradientColor" to "#ffffff"
            )
        )
    )
}

@Composable
fun HtmlScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    val flixLogger = remember { FlixWebViewLogger() }

    // Login form. Pre-filled from local.properties (flix.username / flix.password) when set.
    var username by remember { mutableStateOf(BuildConfig.FLIX_USERNAME) }
    var password by remember { mutableStateOf(BuildConfig.FLIX_PASSWORD) }
    var useSandbox by remember { mutableStateOf(true) }

    // Demo product
    var mpn by remember { mutableStateOf("lego_10297") }
    var ean by remember { mutableStateOf("5702016913941") }
    var distId by remember { mutableStateOf("6") }
    var isoCode by remember { mutableStateOf("it") }

    var formExpanded by remember { mutableStateOf(true) }
    var isInitializing by remember { mutableStateOf(false) }
    var initError by remember { mutableStateOf<Throwable?>(null) }

    // Content
    var configuration by remember { mutableStateOf<WebViewConfiguration?>(null) }
    var loadKey by remember { mutableIntStateOf(0) }
    var webViewState by remember { mutableStateOf<WebViewState?>(null) }
    var webViewHeightPx by remember { mutableIntStateOf(0) }
    var columnTopOnScreen by remember { mutableIntStateOf(0) }

    // Authenticates with the entered credentials, then loads the product content.
    fun loadContent() {
        if (isInitializing) return
        coroutineScope.launch {
            isInitializing = true
            initError = null
            configuration = null
            webViewState = null
            webViewHeightPx = 0
            try {
                withContext(Dispatchers.IO) {
                    FlixMedia.initialize(
                        context = context,
                        username = username.trim(),
                        password = password,
                        useSandbox = useSandbox
                    )
                }
                configuration = buildConfiguration(mpn.trim(), ean.trim(), distId.trim(), isoCode.trim())
                loadKey++
                formExpanded = false
            } catch (e: Exception) {
                // initialize() throws a FlixMediaError when authentication fails.
                initError = e
            } finally {
                isInitializing = false
            }
        }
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
                            // Report the Add to Cart event to Flix, then continue with the app's own logic.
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
                    columnTopOnScreen = coords.positionInWindow().y.toInt()
                }
        ) {
            // ---- Login + product form ----
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { formExpanded = !formExpanded }
                ) {
                    Text(
                        text = "Login & product",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Text(text = if (formExpanded) "Hide" else "Edit")
                }

                if (formExpanded) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text("Username") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(vertical = 8.dp)
                    ) {
                        Text("Production", modifier = Modifier.padding(end = 8.dp))
                        Switch(checked = useSandbox, onCheckedChange = { useSandbox = it })
                        Text("Alpha", modifier = Modifier.padding(start = 8.dp))
                    }
                    OutlinedTextField(
                        value = mpn, onValueChange = { mpn = it },
                        label = { Text("MPN") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = ean, onValueChange = { ean = it },
                        label = { Text("EAN") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = distId, onValueChange = { distId = it },
                        label = { Text("Distributor ID") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = isoCode, onValueChange = { isoCode = it },
                        label = { Text("Language code") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = { loadContent() },
                        enabled = !isInitializing && username.isNotBlank() && password.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (isInitializing) "Signing in..." else "Load Content")
                    }
                }
            }
            HorizontalDivider()

            // ---- Product header ----
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_menu_gallery),
                    contentDescription = "Product placeholder",
                    modifier = Modifier.size(80.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Product Name",
                    style = MaterialTheme.typography.titleMedium,
                    fontSize = 18.sp
                )
            }

            // ---- Flix content ----
            val error = initError ?: (webViewState as? WebViewState.Error)?.throwable
            val currentConfiguration = configuration

            when {
                error != null -> ErrorPanel(message = error.localizedMessage, onRetry = { loadContent() })

                isInitializing -> LoadingPanel()

                currentConfiguration != null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (webViewHeightPx > 0) webViewHeightPx.dp else 200.dp)
                    ) {
                        key(loadKey) {
                            FlixWebView(
                                configuration = currentConfiguration,
                                modifier = Modifier.fillMaxSize(),
                                logger = flixLogger,
                                onHeightChange = { newHeightPx -> webViewHeightPx = newHeightPx },
                                onStateChange = { state -> webViewState = state },
                                onRequestScroll = { absoluteYpx, animated ->
                                    coroutineScope.launch {
                                        val targetOffset = (absoluteYpx - columnTopOnScreen).coerceAtLeast(0)
                                        try {
                                            if (animated) scrollState.animateScrollTo(targetOffset)
                                            else scrollState.scrollTo(targetOffset)
                                        } catch (_: Throwable) { /* ignore */ }
                                    }
                                }
                            )
                        }
                        if (webViewState is WebViewState.Loading) {
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .background(color = Color.White),
                                contentAlignment = Alignment.Center
                            ) {
                                LoadingPanel()
                            }
                        }
                    }
                }

                else -> Text(
                    text = "Enter your Flixmedia username and password, then tap Load Content.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }
    }
}

@Composable
private fun LoadingPanel() {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp)
    ) {
        CircularProgressIndicator(modifier = Modifier.size(48.dp))
        Spacer(modifier = Modifier.height(8.dp))
        Text(text = "Loading...", style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun ErrorPanel(message: String?, onRetry: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Warning,
            contentDescription = "Error",
            modifier = Modifier.size(56.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(text = "Something went wrong", style = MaterialTheme.typography.titleSmall)
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = message ?: "Unknown error",
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 8.dp),
            maxLines = 3
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(onClick = onRetry) {
            Text(text = "Retry")
        }
    }
}
