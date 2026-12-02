import 'dart:async';

import 'package:flutter/services.dart';
import 'package:michi_link_mobile/app/app.dart';

class WearableSyncService {
  WearableSyncService({MethodChannel? channel})
    : _channel = channel ?? const MethodChannel(channelName);

  static const String channelName = 'com.pmorales.michi.link/wearable';

  static WearableSyncService instance = WearableSyncService();

  final MethodChannel _channel;
  bool _isHandlerInitialized = false;

  void ensureInitialized({LocalStorageService? localStorage}) {
    if (_isHandlerInitialized) return;
    try {
      if (ServicesBinding.rootIsolateToken == null) return;
      _isHandlerInitialized = true;
      _channel.setMethodCallHandler((call) async {
        final storage =
            localStorage ??
            (getIt.isRegistered<LocalStorageService>()
                ? getIt<LocalStorageService>()
                : null);

        switch (call.method) {
          case 'onWatchSelectedCollar':
            final deviceId = call.arguments?.toString();
            if (deviceId != null && deviceId.isNotEmpty) {
              storage?.saveSelectedCollarId(deviceId: deviceId);
            }
          case 'onWatchRequestedSync':
            if (storage != null) {
              await syncCollars(
                collars: storage.getCollars(),
                selectedCollarId: storage.getSelectedCollarId(),
                languageCode: storage.getLanguage()?.languageCode,
              );
            }
        }
      });
    } on Object catch (_) {}
  }

  Future<void> syncCollars({
    required List<String> collars,
    String? selectedCollarId,
    String? languageCode,
  }) async {
    try {
      if (ServicesBinding.rootIsolateToken == null) return;
      await _channel.invokeMethod<bool>('syncCollars', <String, dynamic>{
        'collars': collars,
        'selectedCollarId': selectedCollarId,
        'language': ?languageCode,
      });
    } on Object catch (_) {}
  }

  Future<void> notifyCollarAdded({
    required String deviceId,
    required List<String> collars,
    String? selectedCollarId,
  }) async {
    try {
      if (ServicesBinding.rootIsolateToken == null) return;
      await _channel.invokeMethod<bool>('notifyCollarAdded', <String, dynamic>{
        'deviceId': deviceId,
        'collars': collars,
        'selectedCollarId': selectedCollarId,
      });
    } on Object catch (_) {}
  }

  Future<void> notifyCollarRemoved({
    required String deviceId,
    required List<String> collars,
    String? selectedCollarId,
  }) async {
    try {
      if (ServicesBinding.rootIsolateToken == null) return;
      await _channel.invokeMethod<bool>(
        'notifyCollarRemoved',
        <String, dynamic>{
          'deviceId': deviceId,
          'collars': collars,
          'selectedCollarId': selectedCollarId,
        },
      );
    } on Object catch (_) {}
  }

  Future<void> notifyCollarSelected({
    String? selectedCollarId,
    List<String>? collars,
  }) async {
    try {
      if (ServicesBinding.rootIsolateToken == null) return;
      await _channel.invokeMethod<bool>(
        'notifyCollarSelected',
        <String, dynamic>{
          'selectedCollarId': selectedCollarId,
          'collars': ?collars,
        },
      );
    } on Object catch (_) {}
  }

  Future<void> notifyLanguageChanged({required String languageCode}) async {
    try {
      if (ServicesBinding.rootIsolateToken == null) return;
      await _channel.invokeMethod<bool>(
        'notifyLanguageChanged',
        <String, dynamic>{'language': languageCode},
      );
    } on Object catch (_) {}
  }
}
