package com.shirsh.flutter_doc_scanner

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.net.Uri
import android.util.Log
import androidx.core.app.ActivityCompat.startIntentSenderForResult
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import io.flutter.embedding.engine.plugins.FlutterPlugin
import io.flutter.embedding.engine.plugins.activity.ActivityAware
import io.flutter.embedding.engine.plugins.activity.ActivityPluginBinding
import io.flutter.plugin.common.MethodCall
import io.flutter.plugin.common.MethodChannel
import io.flutter.plugin.common.MethodChannel.MethodCallHandler
import io.flutter.plugin.common.MethodChannel.Result
import io.flutter.plugin.common.PluginRegistry.ActivityResultListener
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

class FlutterDocScannerPlugin : MethodCallHandler, ActivityResultListener,
    FlutterPlugin, ActivityAware {
    private var channel: MethodChannel? = null
    private var activityBinding: ActivityPluginBinding? = null
    private var applicationContext: Context? = null
    private val CHANNEL = "flutter_doc_scanner"
    private var activity: Activity? = null
    private var pendingResult: MethodChannel.Result? = null

    private val REQUEST_CODE_SCAN = 213312
    private val REQUEST_CODE_SCAN_URI = 214412
    private val REQUEST_CODE_SCAN_IMAGES = 215512
    private val REQUEST_CODE_SCAN_PDF = 216612
    private val DEFAULT_PAGE_LIMIT = 4
    private val PREFS_NAME = "flutter_doc_scanner_prefs"
    private val KEY_PENDING_REQUEST_CODE = "pending_request_code"
    private val KEY_LOST_PAYLOAD = "lost_scan_payload"
    private val RECOVERED_DIR = "flutter_doc_scanner_recovered"
    private val TAG = FlutterDocScannerPlugin::class.java.simpleName

    override fun onMethodCall(call: MethodCall, result: Result) {
        when (call.method) {
            "getPlatformVersion" -> result.success("Android ${android.os.Build.VERSION.RELEASE}")
            "getScanDocuments" -> startDocumentScan(
                result,
                call.arguments as? Map<*, *>,
                REQUEST_CODE_SCAN,
                intArrayOf(
                    GmsDocumentScannerOptions.RESULT_FORMAT_JPEG,
                    GmsDocumentScannerOptions.RESULT_FORMAT_PDF
                )
            )
            "getScannedDocumentAsImages" -> startDocumentScan(
                result,
                call.arguments as? Map<*, *>,
                REQUEST_CODE_SCAN_IMAGES,
                intArrayOf(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
            )
            "getScannedDocumentAsPdf" -> startDocumentScan(
                result,
                call.arguments as? Map<*, *>,
                REQUEST_CODE_SCAN_PDF,
                intArrayOf(GmsDocumentScannerOptions.RESULT_FORMAT_PDF)
            )
            "getScanDocumentsUri" -> startDocumentScan(
                result,
                call.arguments as? Map<*, *>,
                REQUEST_CODE_SCAN_URI,
                intArrayOf(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
            )
            "retrieveLostData" -> {
                result.success(consumeLostPayload())
            }
            else -> result.notImplemented()
        }
    }

    private fun startDocumentScan(
        result: Result,
        arguments: Map<*, *>?,
        requestCode: Int,
        resultFormats: IntArray
    ) {
        val currentActivity = activity
        if (currentActivity == null) {
            result.error("NO_ACTIVITY", "Document scanner requires a foreground activity.", null)
            return
        }

        if (pendingResult != null) {
            result.error("SCAN_IN_PROGRESS", "Another scan is already running.", null)
            return
        }

        val pageLimit = (arguments?.get("page") as? Int)?.coerceAtLeast(1) ?: DEFAULT_PAGE_LIMIT
        val scannerMode = parseScannerMode(arguments?.get("scannerMode") as? String)
        val galleryImportAllowed = arguments?.get("galleryImportAllowed") as? Boolean ?: true

        pendingResult = result
        savePendingRequestCode(requestCode)
        clearLostPayload()
        launchDocumentScanner(
            currentActivity,
            pageLimit,
            requestCode,
            resultFormats,
            scannerMode,
            galleryImportAllowed
        )
    }

    private fun parseScannerMode(mode: String?): Int {
        return when (mode) {
            "base" -> GmsDocumentScannerOptions.SCANNER_MODE_BASE
            "full" -> GmsDocumentScannerOptions.SCANNER_MODE_FULL
            "baseWithFilter" -> GmsDocumentScannerOptions.SCANNER_MODE_BASE_WITH_FILTER
            // Default to BASE_WITH_FILTER instead of FULL to significantly reduce ML Kit RAM usage.
            else -> GmsDocumentScannerOptions.SCANNER_MODE_BASE_WITH_FILTER
        }
    }

    private fun launchDocumentScanner(
        currentActivity: Activity,
        pageLimit: Int,
        requestCode: Int,
        resultFormats: IntArray,
        scannerMode: Int,
        galleryImportAllowed: Boolean
    ) {
        val options = GmsDocumentScannerOptions.Builder()
            .setGalleryImportAllowed(galleryImportAllowed)
            .setPageLimit(pageLimit)
            .setScannerMode(scannerMode)
        if (resultFormats.isNotEmpty()) {
            val firstFormat = resultFormats.first()
            val remainingFormats = resultFormats.drop(1).toIntArray()
            options.setResultFormats(firstFormat, *remainingFormats)
        }
        val builtOptions = options.build()

        GmsDocumentScanning.getClient(builtOptions)
            .getStartScanIntent(currentActivity)
            .addOnSuccessListener { intentSender: IntentSender ->
                try {
                    startIntentSenderForResult(
                        currentActivity,
                        intentSender,
                        requestCode,
                        null,
                        0,
                        0,
                        0,
                        null
                    )
                } catch (e: Exception) {
                    Log.e(TAG, "Unable to launch document scanner", e)
                    clearPendingRequestCode()
                    finishWithError("Unable to launch document scanner", e)
                }
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "Unable to start document scanner", e)
                clearPendingRequestCode()
                finishWithError("Unable to start document scanner", e)
            }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?): Boolean {
        val isScanRequest = requestCode == REQUEST_CODE_SCAN ||
            requestCode == REQUEST_CODE_SCAN_PDF ||
            requestCode == REQUEST_CODE_SCAN_IMAGES ||
            requestCode == REQUEST_CODE_SCAN_URI

        if (!isScanRequest) return false

        val hasPendingMethodCall = pendingResult != null
        val hadPersistedRequest = getPendingRequestCode() == requestCode
        if (!hasPendingMethodCall && !hadPersistedRequest) {
            return false
        }

        clearPendingRequestCode()

        return when (requestCode) {
            REQUEST_CODE_SCAN, REQUEST_CODE_SCAN_PDF -> {
                handlePdfResult(resultCode, data, persistIfDetached = !hasPendingMethodCall)
                true
            }

            REQUEST_CODE_SCAN_IMAGES, REQUEST_CODE_SCAN_URI -> {
                handleImageResult(resultCode, data, persistIfDetached = !hasPendingMethodCall)
                true
            }

            else -> false
        }
    }

    private fun handlePdfResult(
        resultCode: Int,
        data: Intent?,
        persistIfDetached: Boolean
    ) {
        when (resultCode) {
            Activity.RESULT_OK -> {
                val pdf = GmsDocumentScanningResult.fromActivityResultIntent(data)?.getPdf()
                if (pdf != null) {
                    val uriToReturn = if (persistIfDetached) {
                        copyUriToRecoveredFile(pdf.getUri(), "pdf") ?: pdf.getUri().toString()
                    } else {
                        pdf.getUri().toString()
                    }
                    val payload = mapOf(
                        "pdfUri" to uriToReturn,
                        "pageCount" to pdf.getPageCount(),
                    )
                    if (persistIfDetached) {
                        saveLostPayload(
                            JSONObject().apply {
                                put("type", "pdf")
                                put("pdfUri", uriToReturn)
                                put("pageCount", pdf.getPageCount())
                            }
                        )
                    } else {
                        finishWithSuccess(payload)
                    }
                } else if (!persistIfDetached) {
                    finishWithError("No PDF result returned")
                }
            }

            Activity.RESULT_CANCELED -> {
                if (!persistIfDetached) {
                    finishWithSuccess(null)
                }
            }

            else -> {
                if (!persistIfDetached) {
                    finishWithError("Failed to scan document (code $resultCode)")
                }
            }
        }
    }

    private fun handleImageResult(
        resultCode: Int,
        data: Intent?,
        persistIfDetached: Boolean
    ) {
        when (resultCode) {
            Activity.RESULT_OK -> {
                val pages = GmsDocumentScanningResult.fromActivityResultIntent(data)?.getPages()
                val rawUris = pages?.mapNotNull { page -> page.getImageUri() } ?: emptyList()
                val imageUris = if (persistIfDetached) {
                    rawUris.mapNotNull { uri -> copyUriToRecoveredFile(uri, "jpg") ?: uri.toString() }
                } else {
                    rawUris.map { it.toString() }
                }

                if (imageUris.isNotEmpty()) {
                    if (persistIfDetached) {
                        saveLostPayload(
                            JSONObject().apply {
                                put("type", "images")
                                put("images", JSONArray(imageUris))
                                put("count", imageUris.size)
                            }
                        )
                    } else {
                        finishWithSuccess(
                            mapOf(
                                "images" to imageUris,
                                "count" to imageUris.size,
                                "Uri" to imageUris, // Backward compatible keys
                                "Count" to imageUris.size,
                            )
                        )
                    }
                } else if (!persistIfDetached) {
                    finishWithError("No image results returned")
                }
            }

            Activity.RESULT_CANCELED -> {
                if (!persistIfDetached) {
                    finishWithSuccess(null)
                }
            }

            else -> {
                if (!persistIfDetached) {
                    finishWithError("Failed to scan document (code $resultCode)")
                }
            }
        }
    }

    private fun copyUriToRecoveredFile(uri: Uri, extension: String): String? {
        val ctx = applicationContext ?: activity?.applicationContext ?: return null
        return try {
            val recoveredDir = File(ctx.filesDir, RECOVERED_DIR)
            if (!recoveredDir.exists()) {
                recoveredDir.mkdirs()
            }
            val destFile = File(recoveredDir, "scan_${System.currentTimeMillis()}_${uri.hashCode()}.$extension")
            ctx.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
            } ?: return null
            Uri.fromFile(destFile).toString()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to persist scanned URI: $uri", e)
            null
        }
    }

    private fun getPrefs() =
        (applicationContext ?: activity?.applicationContext)
            ?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun savePendingRequestCode(requestCode: Int) {
        getPrefs()?.edit()?.putInt(KEY_PENDING_REQUEST_CODE, requestCode)?.apply()
    }

    private fun getPendingRequestCode(): Int {
        return getPrefs()?.getInt(KEY_PENDING_REQUEST_CODE, -1) ?: -1
    }

    private fun clearPendingRequestCode() {
        getPrefs()?.edit()?.remove(KEY_PENDING_REQUEST_CODE)?.apply()
    }

    private fun saveLostPayload(json: JSONObject) {
        getPrefs()?.edit()?.putString(KEY_LOST_PAYLOAD, json.toString())?.apply()
    }

    private fun clearLostPayload() {
        getPrefs()?.edit()?.remove(KEY_LOST_PAYLOAD)?.apply()
    }

    private fun consumeLostPayload(): Map<String, Any>? {
        val prefs = getPrefs() ?: return null
        val raw = prefs.getString(KEY_LOST_PAYLOAD, null) ?: return null
        prefs.edit().remove(KEY_LOST_PAYLOAD).apply()
        return try {
            val json = JSONObject(raw)
            when (json.optString("type")) {
                "pdf" -> mapOf(
                    "type" to "pdf",
                    "pdfUri" to json.getString("pdfUri"),
                    "pageCount" to json.optInt("pageCount", 1)
                )
                "images" -> {
                    val array = json.getJSONArray("images")
                    val list = List(array.length()) { i -> array.getString(i) }
                    mapOf(
                        "type" to "images",
                        "images" to list,
                        "count" to list.size,
                        "Uri" to list,
                        "Count" to list.size
                    )
                }
                else -> null
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to parse recovered scan payload", e)
            null
        }
    }

    private fun finishWithSuccess(payload: Any?) {
        pendingResult?.success(payload)
        pendingResult = null
    }

    private fun finishWithError(message: String, throwable: Throwable? = null) {
        pendingResult?.error("SCAN_FAILED", message, throwable?.localizedMessage)
        pendingResult = null
    }

    override fun onAttachedToEngine(binding: FlutterPlugin.FlutterPluginBinding) {
        applicationContext = binding.applicationContext
        channel = MethodChannel(binding.binaryMessenger, CHANNEL)
        channel?.setMethodCallHandler(this)
    }

    override fun onDetachedFromEngine(binding: FlutterPlugin.FlutterPluginBinding) {
        channel?.setMethodCallHandler(null)
        channel = null
        applicationContext = null
        pendingResult = null
    }

    override fun onAttachedToActivity(binding: ActivityPluginBinding) {
        activityBinding = binding
        activity = binding.activity
        activityBinding?.addActivityResultListener(this)
    }

    override fun onDetachedFromActivityForConfigChanges() {
        onDetachedFromActivity()
    }

    override fun onReattachedToActivityForConfigChanges(binding: ActivityPluginBinding) {
        onAttachedToActivity(binding)
    }

    override fun onDetachedFromActivity() {
        activityBinding?.removeActivityResultListener(this)
        activityBinding = null
        activity = null
        // Keep pendingResult intact across Activity recreation so the cached FlutterEngine
        // receives the ActivityResult when MainActivity reattaches.
    }
}
