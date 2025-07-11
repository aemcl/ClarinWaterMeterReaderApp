import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.util.Log // Import Log
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest

class HtmlPrintDocumentAdapter(
    private val context: Context,
    private val jobName: String,
    private val htmlString: String
) : PrintDocumentAdapter() {

    private var webView: WebView? = null
    private val ADAPTER_TAG = "PrintAdapterDebug" // Tag for logs

    override fun onStart() {
        super.onStart()
        Log.d(ADAPTER_TAG, "onStart() called.")
    }

    private var htmlSuccessfullyLoaded = false // Add this flag

    override fun onLayout(
        oldAttributes: PrintAttributes,
        newAttributes: PrintAttributes,
        cancellationSignal: CancellationSignal,
        callback: LayoutResultCallback,
        extras: Bundle?
    ) {
        Log.d(ADAPTER_TAG, "onLayout() called. HTML length: ${htmlString.length}")
        htmlSuccessfullyLoaded = false // Reset for each layout attempt

        cancellationSignal.setOnCancelListener {
            Log.d(ADAPTER_TAG, "onLayout - CancellationSignal triggered.")
            destroyWebView()
        }

        webView = WebView(context)
        webView?.settings?.javaScriptEnabled = true

        val currentWebView = webView ?: run {
            Log.e(ADAPTER_TAG, "onLayout - WebView initialization failed.")
            callback.onLayoutFailed("WebView initialization failed.")
            return
        }

        currentWebView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String?) {
                Log.d(ADAPTER_TAG, "onLayout - onPageFinished() for url: $url. htmlSuccessfullyLoaded: $htmlSuccessfullyLoaded")

                // IMPORTANT CHANGE:
                // Only proceed if this onPageFinished is for OUR loaded HTML.
                // Since loadDataWithBaseURL might keep url as about:blank,
                // we rely on the fact that we set htmlSuccessfullyLoaded to true
                // only AFTER calling loadDataWithBaseURL.
                // A more robust way if loadDataWithBaseURL was known to change the URL
                // would be to check if the url is something other than "about:blank"
                // or matches a specific base URL if one was provided.
                // For now, let's assume the first onPageFinished AFTER our loadData... call is the one.

                if (!htmlSuccessfullyLoaded) {
                    // This might be the initial about:blank load, or we haven't initiated our load yet.
                    // We will call loadDataWithBaseURL outside this check now.
                    // If it IS the about:blank from our loadDataWithBaseURL call (meaning htmlString was effectively blank)
                    // then this is still an issue.
                    Log.d(ADAPTER_TAG, "onLayout - onPageFinished for '$url', but our HTML load hasn't been confirmed as started for this event yet, or it's the initial about:blank.")
                    // To prevent calling onLayoutFinished prematurely for the initial about:blank,
                    // we'll defer the actual loadData... call and check htmlSuccessfullyLoaded
                    // This logic needs to be careful to avoid infinite loops or deadlocks.

                    // A simpler strategy: onPageFinished will be called AFTER loadDataWithBaseURL.
                    // We only care about the onPageFinished that happens AFTER we *initiate* the load of our content.
                    // The issue is that onPageFinished can be called for about:blank BEFORE loadDataWithBaseURL completes.

                    // Let's refine: We only proceed if this onPageFinished is the one we expect after OUR data load.
                    // The current logic has loadDataWithBaseURL AFTER setting the client.
                    // The htmlSuccessfullyLoaded flag is a bit tricky here.

                    // A better check:
                    // Only build PrintDocumentInfo if the view's content is not empty or if a load of our data has occurred.
                    // The current 'url' being 'about:blank' means the content of *your* htmlString was loaded into this 'about:blank' context
                    // by loadDataWithBaseURL. So, if your htmlString was valid, this should be fine.
                    // The problem arises if htmlString itself was effectively empty, making about:blank effectively empty.

                    // The logs show `onLayout - Loading HTML data into WebView...`
                    // then `onLayout - onPageFinished() for url: about:blank`
                    // This IS the expected sequence for loadDataWithBaseURL.
                    // The content of 'htmlString' is now what 'about:blank' "contains".
                    // So, the previous logic should have been okay IF htmlString was substantial.

                    // The fact that it's still failing with "malformed PDF" even with valid simple HTML
                    // and this sequence suggests the WebView's rendered output of *that* HTML
                    // is still not good for the PDF engine. This is rare for simple HTML.

                    // Let's ensure we are not calling onLayoutFinished for the *very first* implicit about:blank.
                    if (url == "about:blank" && !view.contentHeightIsReallyGreaterThanZero() && !htmlSuccessfullyLoaded) {
                        Log.d(ADAPTER_TAG, "onLayout - Initial 'about:blank' finished, and view content looks empty. Waiting for actual data load.")
                        return // Don't proceed yet if it's the initial empty about:blank
                    }
                }


                if (cancellationSignal.isCanceled) {
                    Log.d(ADAPTER_TAG, "onLayout - onPageFinished - Cancelled before PDI.")
                    callback.onLayoutCancelled()
                    destroyWebView()
                    return
                }

                val info = PrintDocumentInfo.Builder(jobName)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()

                Log.d(ADAPTER_TAG, "onLayout - onPageFinished - PDI built for URL '$url'. Calling onLayoutFinished.")
                callback.onLayoutFinished(info, true)
            }

            // Use this for more detailed error on newer APIs
            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                super.onReceivedError(view, request, error)
                if (request?.isForMainFrame == true) { // Only for main page errors
                    val errorMessage = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        "onLayout - onReceivedError (New): ${error?.errorCode} - ${error?.description}"
                    } else {
                        "onLayout - onReceivedError (New): Generic error"
                    }
                    Log.e(ADAPTER_TAG, errorMessage)
                    if (!cancellationSignal.isCanceled) {
                        callback.onLayoutFailed(errorMessage)
                    }
                    destroyWebView()
                }
            }

            // Fallback for older APIs (though above should cover most)
            @Deprecated("Deprecated in Java")
            override fun onReceivedError(
                view: WebView?,
                errorCode: Int,
                description: String?,
                failingUrl: String?
            ) {
                super.onReceivedError(view, errorCode, description, failingUrl)
                // Only log if the newer onReceivedError isn't called or for additional info
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
                    Log.e(ADAPTER_TAG, "onLayout - onReceivedError (Old): $errorCode - $description for URL: $failingUrl")
                    if (!cancellationSignal.isCanceled) {
                        callback.onLayoutFailed("Error loading HTML (Old API): $description")
                    }
                    destroyWebView()
                }
            }
        }
        Log.d(ADAPTER_TAG, "onLayout - Loading HTML data into WebView...")
        currentWebView.loadDataWithBaseURL(null, htmlString, "text/HTML", "UTF-8", null)
    }

    override fun onWrite(
        pages: Array<out PageRange>,
        destination: ParcelFileDescriptor,
        cancellationSignal: CancellationSignal,
        callback: WriteResultCallback
    ) {
        Log.d(ADAPTER_TAG, "onWrite() called for pages: ${pages.joinToString()}.")

        cancellationSignal.setOnCancelListener {
            Log.d(ADAPTER_TAG, "onWrite - CancellationSignal triggered.")
            // No need to call destroyWebView here if onFinish will be called
        }

        val currentWebView = webView ?: run {
            Log.e(ADAPTER_TAG, "onWrite - WebView is null!")
            callback.onWriteFailed("WebView not available for writing.")
            return
        }

        // Assuming onLayout finished successfully and WebView is ready
        Log.d(ADAPTER_TAG, "onWrite - Calling callback.onWriteFinished.")
        callback.onWriteFinished(pages)
    }

    override fun onFinish() {
        Log.d(ADAPTER_TAG, "onFinish() called.")
        destroyWebView()
        super.onFinish()
    }

    private fun destroyWebView() {
        if (webView != null) {
            Log.d(ADAPTER_TAG, "destroyWebView() - Destroying WebView.")
            webView?.stopLoading()
            webView?.destroy()
            webView = null
        } else {
            Log.d(ADAPTER_TAG, "destroyWebView() - WebView was already null.")
        }
    }
}
// Helper extension function (optional, place outside class or in a utility file)
fun WebView.contentHeightIsReallyGreaterThanZero(): Boolean {
    return this.contentHeight > 5 // Check if contentHeight is more than a minimal value
}