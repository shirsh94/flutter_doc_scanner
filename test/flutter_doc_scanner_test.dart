import 'package:flutter_test/flutter_test.dart';
import 'package:flutter_doc_scanner/flutter_doc_scanner.dart';
import 'package:flutter_doc_scanner/flutter_doc_scanner_platform_interface.dart';
import 'package:flutter_doc_scanner/flutter_doc_scanner_method_channel.dart';
import 'package:plugin_platform_interface/plugin_platform_interface.dart';

class MockFlutterDocScannerPlatform
    with MockPlatformInterfaceMixin
    implements FlutterDocScannerPlatform {
  @override
  Future<String?> getPlatformVersion() => Future.value('42');

  @override
  Future<dynamic> getScanDocuments([
    int page = 4,
    DocumentScannerMode scannerMode = DocumentScannerMode.baseWithFilter,
    bool galleryImportAllowed = true,
  ]) =>
      Future.value();

  @override
  Future<dynamic> getScannedDocumentAsImages([
    int page = 4,
    DocumentScannerMode scannerMode = DocumentScannerMode.baseWithFilter,
    bool galleryImportAllowed = true,
  ]) =>
      Future.value();

  @override
  Future<dynamic> getScannedDocumentAsPdf([
    int page = 4,
    DocumentScannerMode scannerMode = DocumentScannerMode.baseWithFilter,
    bool galleryImportAllowed = true,
  ]) =>
      Future.value();

  @override
  Future<dynamic> getScanDocumentsUri([
    int page = 4,
    DocumentScannerMode scannerMode = DocumentScannerMode.baseWithFilter,
    bool galleryImportAllowed = true,
  ]) =>
      Future.value();

  @override
  Future<dynamic> retrieveLostData() => Future.value();
}

void main() {
  final FlutterDocScannerPlatform initialPlatform =
      FlutterDocScannerPlatform.instance;

  test('$MethodChannelFlutterDocScanner is the default instance', () {
    expect(initialPlatform, isInstanceOf<MethodChannelFlutterDocScanner>());
  });

  test('getPlatformVersion', () async {
    FlutterDocScanner flutterDocScannerPlugin = FlutterDocScanner();
    MockFlutterDocScannerPlatform fakePlatform =
        MockFlutterDocScannerPlatform();
    FlutterDocScannerPlatform.instance = fakePlatform;

    expect(await flutterDocScannerPlugin.getPlatformVersion(), '42');
  });
}
