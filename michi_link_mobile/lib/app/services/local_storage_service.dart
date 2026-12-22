import 'package:material_ui/material_ui.dart';
import 'package:michi_link_mobile/app/app.dart';
import 'package:uuid/uuid.dart';

class LocalStorageService {
  new({required this._localStorageRepository});

  final LocalStorageRepository _localStorageRepository;
  String? _cachedDeviceId;

  Future<void> initialize() async {
    await _localStorageRepository.initialize();
  }

  void saveLanguage({required Locale language}) {
    _localStorageRepository.saveLanguage(language: language);
  }

  Locale? getLanguage() {
    return _localStorageRepository.getLanguage();
  }

  void saveTheme({required ThemeMode theme}) {
    _localStorageRepository.saveTheme(theme: theme);
  }

  ThemeMode? getTheme() {
    return _localStorageRepository.getTheme();
  }

  void saveBaseColor({required Color baseColor}) {
    _localStorageRepository.saveBaseColor(baseColor: baseColor);
  }

  Color? getBaseColor() {
    return _localStorageRepository.getBaseColor();
  }

  void saveFontFamily({required String fontFamily}) {
    _localStorageRepository.saveFontFamily(fontFamily: fontFamily);
  }

  String? getFontFamily() {
    return _localStorageRepository.getFontFamily();
  }

  void saveCollars({required List<String> collars}) {
    _localStorageRepository.saveCollars(collars: collars);
  }

  List<String> getCollars() {
    return _localStorageRepository.getCollars();
  }

  Stream<List<String>> getCollarsStream() {
    return _localStorageRepository.getCollarsStream();
  }

  void saveSelectedCollarId({String? deviceId}) {
    _localStorageRepository.saveSelectedCollarId(deviceId: deviceId);
  }

  String? getSelectedCollarId() {
    return _localStorageRepository.getSelectedCollarId();
  }

  Stream<String?> getSelectedCollarIdStream() {
    return _localStorageRepository.getSelectedCollarIdStream();
  }

  String getDeviceId() {
    if (_cachedDeviceId != null && _cachedDeviceId!.isNotEmpty) {
      return _cachedDeviceId!;
    }
    final storedId = _localStorageRepository.getDeviceId();
    if (storedId != null && storedId.isNotEmpty) {
      _cachedDeviceId = storedId;
      return storedId;
    }
    final newId = const Uuid().v4();
    _cachedDeviceId = newId;
    _localStorageRepository.saveDeviceId(deviceId: newId);
    return newId;
  }

  void saveDeviceId({required String deviceId}) {
    _cachedDeviceId = deviceId;
    _localStorageRepository.saveDeviceId(deviceId: deviceId);
  }
}
