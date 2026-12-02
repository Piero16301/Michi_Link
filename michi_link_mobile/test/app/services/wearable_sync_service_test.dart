import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';
import 'package:michi_link_mobile/app/app.dart';
import 'package:mocktail/mocktail.dart';

class MockLocalStorageServiceInternal extends Mock
    implements LocalStorageService;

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

    test('syncCollars includes language when provided', () async {
      await service.syncCollars(
        collars: ['COLLAR_1'],
        selectedCollarId: 'COLLAR_1',
        languageCode: 'es',
      );

      expect(methodCalls, hasLength(1));
      expect(methodCalls.first.arguments, <String, dynamic>{
        'collars': ['COLLAR_1'],
        'selectedCollarId': 'COLLAR_1',
        'language': 'es',
      });
    });

    test(
      'notifyCollarSelected sends selectedCollarId and optional collars',
      () async {
        await service.notifyCollarSelected(
          selectedCollarId: 'COLLAR_1',
          collars: ['COLLAR_1', 'COLLAR_2'],
        );
        await service.notifyCollarSelected(selectedCollarId: 'COLLAR_2');

        expect(methodCalls, hasLength(2));
        expect(methodCalls[0].method, 'notifyCollarSelected');
        expect(methodCalls[0].arguments, <String, dynamic>{
          'selectedCollarId': 'COLLAR_1',
          'collars': ['COLLAR_1', 'COLLAR_2'],
        });
        expect(methodCalls[1].arguments, <String, dynamic>{
          'selectedCollarId': 'COLLAR_2',
        });
      },
    );

    test('swallows PlatformException across all channel methods', () async {
      TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger
          .setMockMethodCallHandler(channel, (_) async {
            throw PlatformException(code: 'UNAVAILABLE');
          });

      await expectLater(service.syncCollars(collars: ['COLLAR_1']), completes);
      await expectLater(
        service.notifyCollarAdded(deviceId: 'C1', collars: ['C1']),
        completes,
      );
      await expectLater(
        service.notifyCollarRemoved(deviceId: 'C1', collars: const []),
        completes,
      );
      await expectLater(
        service.notifyCollarSelected(selectedCollarId: 'C1'),
        completes,
      );
      await expectLater(
        service.notifyLanguageChanged(languageCode: 'es'),
        completes,
      );
    });

    group('ensureInitialized', () {
      late MockLocalStorageServiceInternal localStorage;

      setUp(() {
        localStorage = MockLocalStorageServiceInternal();
      });

      Future<void> simulateIncomingCall(
        String method, [
        dynamic arguments,
      ]) async {
        final data = const StandardMethodCodec().encodeMethodCall(
          MethodCall(method, arguments),
        );
        await TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger
            .handlePlatformMessage(
              WearableSyncService.channelName,
              data,
              (_) {},
            );
      }

      test('handles onWatchSelectedCollar and onWatchRequestedSync', () async {
        when(
          () => localStorage.saveSelectedCollarId(
            deviceId: any(named: 'deviceId'),
          ),
        ).thenReturn(null);
        when(() => localStorage.getCollars()).thenReturn(['COLLAR_A']);
        when(() => localStorage.getSelectedCollarId()).thenReturn('COLLAR_A');
        when(() => localStorage.getLanguage())
            .thenReturn(const Locale('es', 'ES'));

        service
          ..ensureInitialized(localStorage: localStorage)
          ..ensureInitialized(localStorage: localStorage);

        await simulateIncomingCall('onWatchSelectedCollar', 'COLLAR_A');
        verify(() => localStorage.saveSelectedCollarId(deviceId: 'COLLAR_A'))
            .called(1);

        await simulateIncomingCall('onWatchSelectedCollar', '');
        await simulateIncomingCall('onWatchSelectedCollar');
        verifyNoMoreInteractions(localStorage);

        await simulateIncomingCall('onWatchRequestedSync');
        expect(methodCalls, hasLength(1));
        expect(methodCalls.first.method, 'syncCollars');
        expect(methodCalls.first.arguments, <String, dynamic>{
          'collars': ['COLLAR_A'],
          'selectedCollarId': 'COLLAR_A',
          'language': 'es',
        });
      });

      test('falls back to getIt LocalStorageService when omitted', () async {
        await getIt.reset();
        getIt.registerSingleton<LocalStorageService>(localStorage);
        addTearDown(() async {
          if (getIt.isRegistered<LocalStorageService>()) {
            await getIt.unregister<LocalStorageService>();
          }
        });

        when(
          () => localStorage.saveSelectedCollarId(
            deviceId: any(named: 'deviceId'),
          ),
        ).thenReturn(null);

        service.ensureInitialized();

        await simulateIncomingCall('onWatchSelectedCollar', 'COLLAR_GETIT');
        verify(
          () => localStorage.saveSelectedCollarId(deviceId: 'COLLAR_GETIT'),
        ).called(1);
      });
    });
  });
}
