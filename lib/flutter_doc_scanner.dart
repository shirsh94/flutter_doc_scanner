import 'package:flutter/foundation.dart';
import 'flutter_doc_scanner_platform_interface.dart';

export 'flutter_doc_scanner_platform_interface.dart' show DocumentScannerMode;

class FlutterDocScanner {
  Future<String?> getPlatformVersion() {
    return FlutterDocScannerPlatform.instance.getPlatformVersion();
  }

  Future<dynamic> getScanDocuments({
    int page = 4,
    DocumentScannerMode scannerMode = DocumentScannerMode.baseWithFilter,
    bool galleryImportAllowed = true,
  }) {
    return FlutterDocScannerPlatform.instance.getScanDocuments(
      page,
      scannerMode,
      galleryImportAllowed,
    );
  }

  Future<dynamic> getScannedDocumentAsImages({
    int page = 4,
    DocumentScannerMode scannerMode = DocumentScannerMode.baseWithFilter,
    bool galleryImportAllowed = true,
  }) {
    return FlutterDocScannerPlatform.instance.getScannedDocumentAsImages(
      page,
      scannerMode,
      galleryImportAllowed,
    );
  }

  Future<dynamic> getScannedDocumentAsPdf({
    int page = 4,
    DocumentScannerMode scannerMode = DocumentScannerMode.baseWithFilter,
    bool galleryImportAllowed = true,
  }) {
    return FlutterDocScannerPlatform.instance.getScannedDocumentAsPdf(
      page,
      scannerMode,
      galleryImportAllowed,
    );
  }

  Future<dynamic> getScanDocumentsUri({
    int page = 4,
    DocumentScannerMode scannerMode = DocumentScannerMode.baseWithFilter,
    bool galleryImportAllowed = true,
  }) {
    if (defaultTargetPlatform == TargetPlatform.android) {
      return FlutterDocScannerPlatform.instance.getScanDocumentsUri(
        page,
        scannerMode,
        galleryImportAllowed,
      );
    } else {
      return Future.error(
          "Currently, this feature is supported only on Android Platform");
    }
  }

  Future<dynamic> retrieveLostData() {
    if (defaultTargetPlatform == TargetPlatform.android) {
      return FlutterDocScannerPlatform.instance.retrieveLostData();
    }
    return Future.value(null);
  }
}
