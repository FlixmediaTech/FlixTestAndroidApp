package com.flixmedia.flixtestandroidapp

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.browser.customtabs.CustomTabsIntent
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

// ── Form state ────────────────────────────────────────────────────────────────

data class ProductFormState(
    val mpn: String = "",
    val ean: String = "",
    val distId: String = "",
    val isoCode: String = "",
    val flIsoCode: String = "",
    val brand: String = "",
    val title: String = "",
    val price: String = "",
    val currency: String = "",
)

// ── Link behaviour ────────────────────────────────────────────────────────────

enum class LinkBehaviour { EXTERNAL_BROWSER, IN_APP_BROWSER }

// ── Screen ────────────────────────────────────────────────────────────────────

@Composable
fun HtmlScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    // Form
    var formState by remember { mutableStateOf(ProductFormState()) }
    var formExpanded by remember { mutableStateOf(true) }

    // WebView
    var activeConfig by remember { mutableStateOf<WebViewConfiguration?>(null) }
    var webViewHeightPx by remember { mutableIntStateOf(0) }
    var webViewState by remember { mutableStateOf<WebViewState?>(null) }
    var reloadTrigger by remember { mutableIntStateOf(0) }
    val flixLogger = remember { FlixWebViewLogger() }

    val scrollState = rememberScrollState()
    var columnTopOnScreen by remember { mutableIntStateOf(0) }

    // Auth on launch
    var authError by remember { mutableStateOf<String?>(null) }

    // Environment toggle
    var useSandbox by remember { mutableStateOf(false) }

    // Link behaviour toggle
    var linkBehaviour by remember { mutableStateOf(LinkBehaviour.EXTERNAL_BROWSER) }

    // Re-initialise whenever environment changes
    LaunchedEffect(useSandbox) {
        withContext(Dispatchers.IO) {
            try {
                authError = null
                FlixMedia.initialize(
                    context = context,
                    username = "Flixmediaqa",
                    password = "FlixQa99&$",
                    useSandbox = useSandbox
                )
            } catch (t: Throwable) {
                authError = t.localizedMessage ?: "Authentication failed"
            }
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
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

            // ── Auth error banner ──────────────────────────────────────────
            if (authError != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.errorContainer)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Auth error: $authError",
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // ── Environment toggle ─────────────────────────────────────────
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Environment",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (useSandbox) "Alpha (sandbox)" else "Production",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (useSandbox) MaterialTheme.colorScheme.tertiary
                                else MaterialTheme.colorScheme.secondary
                    )
                }
                Switch(
                    checked = useSandbox,
                    onCheckedChange = {
                        useSandbox = it
                        // Reset content when switching environment
                        activeConfig = null
                        webViewHeightPx = 0
                        webViewState = null
                    }
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            // ── Link behaviour toggle ──────────────────────────────────────
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "External links",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (linkBehaviour == LinkBehaviour.IN_APP_BROWSER)
                            "Open inside app (Custom Tab)"
                        else
                            "Open in system browser",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                Switch(
                    checked = linkBehaviour == LinkBehaviour.IN_APP_BROWSER,
                    onCheckedChange = {
                        linkBehaviour = if (it) LinkBehaviour.IN_APP_BROWSER
                        else LinkBehaviour.EXTERNAL_BROWSER
                    }
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            // ── Accordion form ─────────────────────────────────────────────
            ProductFormAccordion(
                expanded = formExpanded,
                formState = formState,
                onToggle = { formExpanded = !formExpanded },
                onFormChange = { formState = it },
                onLoad = {
                    val params = ProductRequestParameters(
                        mpn = formState.mpn.trim(),
                        ean = formState.ean.trim(),
                        distId = formState.distId.trim(),
                        isoCode = formState.isoCode.trim(),
                        flIsoCode = formState.flIsoCode.trim().ifEmpty { formState.isoCode.trim() },
                        brand = formState.brand.trim(),
                        title = formState.title.trim(),
                        price = formState.price.trim(),
                        currency = formState.currency.trim(),
                    )
                    activeConfig = WebViewConfiguration(
                        params = params,
                        baseURL = "https://www.example.com"
                    )
                    webViewState = null
                    webViewHeightPx = 0
                    reloadTrigger++
                    formExpanded = false
                }
            )

            Spacer(modifier = Modifier.height(16.dp))

            // ── WebView area ───────────────────────────────────────────────
            val config = activeConfig
            if (config != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(webViewHeightPx.dp)
                ) {
                    key(reloadTrigger) {
                        FlixWebView(
                            configuration = config,
                            modifier = Modifier.fillMaxSize(),
                            logger = flixLogger,
                            onHeightChange = { webViewHeightPx = it },
                            onStateChange = { webViewState = it },
                            onRequestScroll = { absoluteYpx, animated ->
                                coroutineScope.launch {
                                    val target = (absoluteYpx - columnTopOnScreen).coerceAtLeast(0)
                                    try {
                                        if (animated) scrollState.animateScrollTo(target)
                                        else scrollState.scrollTo(target)
                                    } catch (_: Throwable) {}
                                }
                            },
                            onShouldOpenExternalLink = { url ->
                                when (linkBehaviour) {
                                    LinkBehaviour.IN_APP_BROWSER -> {
                                        // Open inside the app using Chrome Custom Tab
                                        try {
                                            CustomTabsIntent.Builder().build()
                                                .launchUrl(context, Uri.parse(url))
                                        } catch (_: Exception) {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                        }
                                        true
                                    }
                                    LinkBehaviour.EXTERNAL_BROWSER -> {
                                        // Ask confirmation then open in system browser
                                        android.app.AlertDialog.Builder(context)
                                            .setTitle("Leave the TEST app?")
                                            .setMessage("You are about to open an external link in your browser.")
                                            .setPositiveButton("Open") { _, _ ->
                                                try {
                                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                                } catch (_: Exception) {}
                                            }
                                            .setNegativeButton("Cancel", null)
                                            .show()
                                        true
                                    }
                                }
                            }
                        )
                    }

                    // Loading overlay
                    if (webViewState is WebViewState.Loading) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(Color.Black.copy(alpha = 0.25f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(modifier = Modifier.size(48.dp))
                                Spacer(modifier = Modifier.height(8.dp))
                                Text("Loading...", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }

                // Error state
                val error = (webViewState as? WebViewState.Error)?.throwable
                if (error != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.White)
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Something went wrong", style = MaterialTheme.typography.titleSmall)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = error.localizedMessage ?: "Unknown error",
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 4
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(onClick = { reloadTrigger++ }) {
                                Text("Retry")
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

// ── Accordion component ───────────────────────────────────────────────────────

@Composable
fun ProductFormAccordion(
    expanded: Boolean,
    formState: ProductFormState,
    onToggle: () -> Unit,
    onFormChange: (ProductFormState) -> Unit,
    onLoad: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        // Header / toggle row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggle() }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Product Details",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Icon(
                imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                contentDescription = if (expanded) "Collapse" else "Expand"
            )
        }

        // Animated content
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(),
            exit = shrinkVertically()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HorizontalDivider()
                Spacer(modifier = Modifier.height(4.dp))

                // Required fields label
                Text(
                    text = "Required",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )

                FormField(
                    label = "MPN",
                    value = formState.mpn,
                    placeholder = "e.g. ABC-123",
                    onValueChange = { onFormChange(formState.copy(mpn = it)) }
                )
                FormField(
                    label = "EAN",
                    value = formState.ean,
                    placeholder = "e.g. 0123456789012",
                    keyboardType = KeyboardType.Number,
                    onValueChange = { onFormChange(formState.copy(ean = it)) }
                )
                FormField(
                    label = "Distributor ID",
                    value = formState.distId,
                    placeholder = "e.g. dist_001",
                    onValueChange = { onFormChange(formState.copy(distId = it)) }
                )
                FormField(
                    label = "Language (isoCode)",
                    value = formState.isoCode,
                    placeholder = "e.g. en_GB",
                    onValueChange = { onFormChange(formState.copy(isoCode = it)) }
                )

                Spacer(modifier = Modifier.height(4.dp))

                // Optional fields label
                Text(
                    text = "Optional",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Bold
                )

                FormField(
                    label = "FL ISO Code",
                    value = formState.flIsoCode,
                    placeholder = "Defaults to isoCode if empty",
                    onValueChange = { onFormChange(formState.copy(flIsoCode = it)) }
                )
                FormField(
                    label = "Brand",
                    value = formState.brand,
                    placeholder = "e.g. Samsung",
                    onValueChange = { onFormChange(formState.copy(brand = it)) }
                )
                FormField(
                    label = "Title",
                    value = formState.title,
                    placeholder = "e.g. Galaxy S24",
                    onValueChange = { onFormChange(formState.copy(title = it)) }
                )
                FormField(
                    label = "Price",
                    value = formState.price,
                    placeholder = "e.g. 999.99",
                    keyboardType = KeyboardType.Decimal,
                    onValueChange = { onFormChange(formState.copy(price = it)) }
                )
                FormField(
                    label = "Currency",
                    value = formState.currency,
                    placeholder = "e.g. GBP",
                    imeAction = ImeAction.Done,
                    onValueChange = { onFormChange(formState.copy(currency = it)) }
                )

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = onLoad,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = formState.mpn.isNotBlank() || formState.ean.isNotBlank()
                ) {
                    Text("Load Content", fontSize = 15.sp)
                }
            }
        }
    }
}

// ── Reusable text field ───────────────────────────────────────────────────────

@Composable
fun FormField(
    label: String,
    value: String,
    placeholder: String = "",
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    onValueChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = { Text(placeholder, style = MaterialTheme.typography.bodySmall) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboardType,
            imeAction = imeAction
        ),
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp)
    )
}
