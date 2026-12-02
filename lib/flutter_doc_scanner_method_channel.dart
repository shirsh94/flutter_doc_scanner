import 'package:flutter/foundation.dart';
import 'package:flutter/services.dart';

import 'flutter_doc_scanner_platform_interface.dart';

/// An implementation of [FlutterDocScannerPlatform] that uses method channels.
class MethodChannelFlutterDocScanner extends FlutterDocScannerPlatform {
  /// The method channel used to interact with the native platform.
  @visibleForTesting
  final methodChannel = const MethodChannel('flutter_doc_scanner');

  Map<String, dynamic> _buildArgs(
    int page,
    DocumentScannerMode scannerMode,
    bool galleryImportAllowed,
  ) {
    return {
      'page': page,
      'scannerMode': scannerMode.name,
      'galleryImportAllowed': galleryImportAllowed,
    };
  }

  @override
  Future<String?> getPlatformVersion() async {
    final version =
        await methodChannel.invokeMethod<String>('getPlatformVersion');
    return version;
  }

  @override
  Future<dynamic> getScanDocuments([
    int page = 4,
    DocumentScannerMode scannerMode = DocumentScannerMode.baseWithFilter,
    bool galleryImportAllowed = true,
  ]) async {
    final data = await methodChannel.invokeMethod<dynamic>(
      'getScanDocuments',
      _buildArgs(page, scannerMode, galleryImportAllowed),
    );
    return data;
  }

  @override
  Future<dynamic> getScannedDocumentAsImages([
    int page = 4,
    DocumentScannerMode scannerMode = DocumentScannerMode.baseWithFilter,
    bool galleryImportAllowed = true,
  ]) async {
    final data = await methodChannel.invokeMethod<dynamic>(
      'getScannedDocumentAsImages',
      _buildArgs(page, scannerMode, galleryImportAllowed),
    );
    return data;
  }

  @override
  Future<dynamic> getScannedDocumentAsPdf([
    int page = 4,
    DocumentScannerMode scannerMode = DocumentScannerMode.baseWithFilter,
    bool galleryImportAllowed = true,
  ]) async {
    final data = await methodChannel.invokeMethod<dynamic>(
      'getScannedDocumentAsPdf',
      _buildArgs(page, scannerMode, galleryImportAllowed),
    );
    return data;
  }

  @override
  Future<dynamic> getScanDocumentsUri([
    int page = 4,
    DocumentScannerMode scannerMode = DocumentScannerMode.baseWithFilter,
    bool galleryImportAllowed = true,
  ]) async {
    final data = await methodChannel.invokeMethod<dynamic>(
      'getScanDocumentsUri',
      _buildArgs(page, scannerMode, galleryImportAllowed),
    );
    return data;
  }

  @override
  Future<dynamic> retrieveLostData() async {
    if (defaultTargetPlatform != TargetPlatform.android) {
      return null;
    }
    return methodChannel.invokeMethod<dynamic>('retrieveLostData');
  }
}
