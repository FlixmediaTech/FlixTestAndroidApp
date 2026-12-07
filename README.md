# FlixTestAndroidApp

The **FlixTestAndroidApp** is a demo Android project showing how to integrate and use the FlixMedia Android SDK inside a Jetpack Compose application.
It demonstrates SDK initialization, configuration, dynamic WebView height management, scroll delegation, and rendering syndicated product content.

The SDK is published on Maven Central as `com.flixmedia.flixmediasdk:flixmediasdk`.

---

## Requirements
- Android 7.0 (API 24) or later
- Kotlin 1.9+ 
- Jetpack Compose
- Internet permission

---

## Setup

### 1. Add the SDK
Make sure `mavenCentral()` is in your repositories (**settings.gradle.kts**):

```
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
}
```

Add the SDK and the libraries it uses to **build.gradle.kts**. The SDK's POM does not declare these libraries yet, so they must be added explicitly:

```
dependencies {
    implementation("com.flixmedia.flixmediasdk:flixmediasdk:1.0.11")

    implementation("com.squareup.retrofit2:retrofit:3.0.0")
    implementation("com.squareup.retrofit2:converter-gson:3.0.0")
    implementation("com.squareup.okhttp3:okhttp:4.11.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.11.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("com.google.android.gms:play-services-ads-identifier:18.2.0")
    implementation("com.google.android.ump:user-messaging-platform:4.0.0")
}
```

---

### 2. Initialize the SDK
Initialize **once at app launch**. `initialize` throws a `FlixMediaError` if authentication fails, so handle the error:

```
LaunchedEffect(Unit) {
    try {
        withContext(Dispatchers.IO) {
            FlixMedia.initialize(
                context = context,
                username = "username",
                password = "password"
            )
        }
    } catch (e: Exception) {
        webViewState = WebViewState.Error(e)
    }
}
```

Alternatively, initialize with a token issued by your backend, and update it when your backend issues a new one:

```
FlixMedia.initialize(context = context, idToken = token.idToken, expiresAt = token.expiresAt)

FlixMedia.updateToken(context = context, idToken = newToken.idToken, expiresAt = newToken.expiresAt)
```

Pass `useSandbox = true` to either `initialize` call to use the test environment.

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
        baseURL = "https://www.example.com",
        // Optional: crop long content and show a Show More button (SDK 1.0.10+)
        contentMode = "compact",
        flixConfig = mapOf(
            "showMore" to mapOf(
                "maxHeight" to 1000,
                "buttonStyle" to "text"
            )
        )
    )
}
```

`contentMode` is `"full"` by default, which renders all content.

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

## Running the demo
The demo opens with a login form. Enter your Flixmedia username and password, choose **Production** or **Alpha**, adjust the product fields if needed (a demo product is pre-filled), and tap **Load Content**. Content loads in compact mode with the Show More button.

To pre-fill the login form during development, add your credentials to `local.properties` in the project root. This file is git-ignored, so the credentials are never committed:

```
flix.username=your-username
flix.password=your-password
```

## Notes
- The SDK is pulled from Maven Central; no manual download is needed.  
- Never hardcode Flixmedia credentials in a distributed app. For production, use the token flow via your backend.  
- Product parameters (`mpn`, `ean`, etc.) must match actual content available in FlixMedia.

---



# FlixMedia Android SDK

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
- Maven artifact `com.flixmedia.flixmediasdk:flixmediasdk`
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
- EmptyToken – The token passed to `initialize` or `updateToken` was empty.
- TokenExpired – The token passed in is expired or about to expire; call `updateToken` with a fresh one.

---

## Troubleshooting
- No content displayed → Check credentials and product parameters.
- Height does not update → Ensure you apply .height(webViewHeightPx.dp).
- Unauthorized or NotInitialized → Reinitialize SDK with valid credentials.

---

## License
© FlixMedia. All rights reserved.

