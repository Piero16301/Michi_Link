import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:michi_link_mobile/app/app.dart';

void main() {
  TestWidgetsFlutterBinding.ensureInitialized();

  group('WearableSyncService', () {
    const channel = MethodChannel(WearableSyncService.channelName);
    late List<MethodCall> methodCalls;
    late WearableSyncService service;

    setUp(() {
      methodCalls = <MethodCall>[];
      TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger
          .setMockMethodCallHandler(channel, (call) async {
            methodCalls.add(call);
            if (call.method == 'isWatchAppPresent') {
              return true;
            }
            return true;
          });
      service = WearableSyncService(channel: channel);
    });

    tearDown(() {
      TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger
          .setMockMethodCallHandler(channel, null);
    });

    test(
      'syncCollars sends collars and selectedCollarId over channel',
      () async {
        await service.syncCollars(
          collars: ['COLLAR_1', 'COLLAR_2'],
          selectedCollarId: 'COLLAR_1',
        );

        expect(methodCalls, hasLength(1));
        expect(methodCalls.first.method, 'syncCollars');
        expect(methodCalls.first.arguments, <String, dynamic>{
          'collars': ['COLLAR_1', 'COLLAR_2'],
          'selectedCollarId': 'COLLAR_1',
        });
      },
    );

    test('notifyCollarAdded sends added collar and updated list', () async {
      await service.notifyCollarAdded(
        deviceId: 'COLLAR_NEW',
        collars: ['COLLAR_NEW'],
        selectedCollarId: 'COLLAR_NEW',
      );

      expect(methodCalls, hasLength(1));
      expect(methodCalls.first.method, 'notifyCollarAdded');
      expect(methodCalls.first.arguments, <String, dynamic>{
        'deviceId': 'COLLAR_NEW',
        'collars': ['COLLAR_NEW'],
        'selectedCollarId': 'COLLAR_NEW',
      });
    });

    test('notifyCollarRemoved sends removed collar and updated list', () async {
      await service.notifyCollarRemoved(
        deviceId: 'COLLAR_OLD',
        collars: const <String>[],
      );

      expect(methodCalls, hasLength(1));
      expect(methodCalls.first.method, 'notifyCollarRemoved');
      expect(methodCalls.first.arguments, <String, dynamic>{
        'deviceId': 'COLLAR_OLD',
        'collars': const <String>[],
        'selectedCollarId': null,
      });
    });

    test('notifyLanguageChanged sends language over channel', () async {
      await service.notifyLanguageChanged(languageCode: 'en');

      expect(methodCalls, hasLength(1));
      expect(methodCalls.first.method, 'notifyLanguageChanged');
      expect(methodCalls.first.arguments, <String, dynamic>{'language': 'en'});
    });
  });
}
