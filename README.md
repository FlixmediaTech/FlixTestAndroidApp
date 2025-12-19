# FlixTestAndroidApp

The **FlixTestAndroidApp** is a demo Android project showing how to integrate and use the FlixMedia Android SDK inside a Jetpack Compose application.
It demonstrates SDK initialization, configuration, dynamic WebView height management, scroll delegation, and rendering syndicated product content.

The latest version of the SDK is always available in the **Releases** section of this repository.

---

## Requirements
- Android 7.0 (API 24) or later
- Kotlin 1.9+ 
- Jetpack Compose
- Internet permission
- FlixMedia Android SDK (.aar)

---

## Setup

### 1. Add the SDK
Download the latest FlixMediaSDK.aar from Releases and place it in:

```
app/libs/FlixMediaSDK.aar
```

Add it to **settings.gradle.kts**:

```
dependencyResolutionManagement {
    repositories {
        ...
        
        flatDir {
            dirs ("libs")
        }
    }
}
```

Add it to **build.gradle.kts**:

```
dependencies {
    implementation(files("libs/flixmediasdk.aar"))
}
```

---

### 2. Initialize the SDK
Initialize **once at app launch**:

```
LaunchedEffect(Unit) {
    withContext(Dispatchers.IO) {
        FlixMedia.initialize(
            context = context,
            username = "username",
            password = "password"
        )
    }
}
```

### 3. Create Product Parameters & Configuration

```
val configuration = remember {
    val params = ProductRequestParameters(
        mpn = "product_mpn",
        ean = "product_ean",
        distId = "product_distId",
        isoCode = "product_isoCode",
        flIsoCode = "product_flIsoCode",
        brand = "product_brand",
        title = "product_title",
        price = "product_price",
        currency = "product_currency",
    )
    WebViewConfiguration(
        params = params,
        baseURL = "https://www.example.com"
    )
}
```

### 4. Track dynamic WebView height

```
var webViewHeightPx by remember { mutableIntStateOf(0) }
```

### 5. Use a scrollable container

```
val scrollState = rememberScrollState()

Column(
    modifier = Modifier.verticalScroll(scrollState)
) {
    // content
}
```

### 6. Add FlixWebView to your layout

```
var webViewState by remember { mutableStateOf<WebViewState?>(null) }

FlixWebView(
    configuration = configuration,
    modifier = Modifier.fillMaxSize(),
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
            if (animated) scrollState.animateScrollTo(targetOffset)
            else scrollState.scrollTo(targetOffset)
        }
    }
)
```

### 7. Apply height to the wrapper

```
Box(
    modifier = Modifier
        .fillMaxWidth()
        .height(webViewHeightPx.dp)
) {
    // FlixWebView
}
```

### 8. Add a logger for logging events (tap on the cart button).

```
val flixLogger = FlixWebViewLogger()

FlixWebView(
    ...
    logger = flixLogger
)
...

Button(
    onClick = {
        flixLogger.callLogFromAppSync("cartButtonTapped")
    },
```

### 9. Run the app

Build and run the app.
The syndicated product content should appear inside your scroll view with dynamic sizing.

## Notes
- Download the SDK from the **Releases** section.  
- Ensure credentials (`username`, `password`) are valid.  
- Product parameters (`mpn`, `ean`, etc.) must match actual content available in FlixMedia.

---



# FlixMedia Android SDK (AAR)

The **FlixMedia Android SDK** embeds syndicated product content (images, videos, HTML) inside Android applications.
It includes:

- A ready-to-use Compose component: FlixWebView
- Automatic HTML retrieval
- Dynamic height support
- Scroll delegation to parent container
- Authentication and secure token handling

---

## Features

- Automatic fetch and rendering of syndicated content
- Dynamic height calculation
- Smooth scrolling between WebView and parent
- Loading state callbacks
- Error callbacks
- Encrypted storage for auth tokens

---

## What’s Included
- `FlixMediaSDK.aar`
- Public types:
  - `FlixMedia` (SDK entry point)
  - `FlixWebView` (Compose webview)
  - `WebViewConfiguration` (immutable configuration)
  - `ProductRequestParameters` (product identifiers & locale)
  - `WebViewState` (loading state enum)
  - `FlixWebViewLogger` (logger for logging the events)

---

## Requirements
- Android 7.0 (API 24) or later
- Kotlin 1.9+
- Jetpack Compose
- Internet permission

---

## Error Handling
`FlixMediaError` may be thrown in the following cases:
- NotInitialized – SDK was not initialized before requesting content.
- InvalidResponse – Server response was malformed or unexpected.
- Unauthorized – Invalid credentials or token issues.
- InvalidStatusCode(code) – A non-successful HTTP status was returned.
- TokenNotFound – No authentication token available; initialize again.

---

## Troubleshooting
- No content displayed → Check credentials and product parameters.
- Height does not update → Ensure you apply .height(webViewHeightPx.dp).
- Unauthorized or NotInitialized → Reinitialize SDK with valid credentials.

---

## License
© FlixMedia. All rights reserved.

