import 'package:auto_marriage_mobile/main.dart';
import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';

void main() {
  testWidgets('validates mobile number before OTP login', (tester) async {
    await tester.pumpWidget(const MarriageRegistrationApp());
    await tester.enterText(find.byKey(const Key('mobile')), '123');
    await tester.tap(find.text('Continue'));
    await tester.pump();
    expect(find.text('Enter a valid 10-digit mobile number'), findsOneWidget);
  });

  testWidgets('development registrar opens registrar dashboard', (tester) async {
    await tester.pumpWidget(const MarriageRegistrationApp(offlineDemo: true));
    await tester.enterText(find.byKey(const Key('mobile')), '9000000000');
    await tester.tap(find.text('Continue'));
    await tester.pump();
    await tester.enterText(find.byKey(const Key('otp')), '123456');
    await tester.tap(find.text('Verify OTP'));
    await tester.pumpAndSettle();
    expect(find.text('Registrar work queue'), findsOneWidget);
  });

  testWidgets('citizen opens application dashboard', (tester) async {
    await tester.pumpWidget(const MarriageRegistrationApp(offlineDemo: true));
    await tester.enterText(find.byKey(const Key('mobile')), '9876543210');
    await tester.tap(find.text('Continue'));
    await tester.pump();
    await tester.enterText(find.byKey(const Key('otp')), '123456');
    await tester.tap(find.text('Verify OTP'));
    await tester.pumpAndSettle();
    expect(find.text('My applications'), findsOneWidget);
    expect(find.text('Start new application'), findsOneWidget);
  });
}
