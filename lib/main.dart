// ignore: deprecated_member_use
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

void main() {
  WidgetsFlutterBinding.ensureInitialized();
  runApp(const JarvisApp());
}

class JarvisApp extends StatelessWidget {
  const JarvisApp({super.key});
  @override
  Widget build(BuildContext context) => MaterialApp(
    debugShowCheckedModeBanner: false,
    title: 'JARVIS',
    theme: ThemeData(
      brightness: Brightness.dark,
      useMaterial3: true,
      scaffoldBackgroundColor: const Color(0xFF070A0F),
      colorScheme: ColorScheme.fromSeed(
        seedColor: const Color(0xFF55D6FF),
        brightness: Brightness.dark,
      ),
    ),
    home: const JarvisHome(),
  );
}

class JarvisHome extends StatefulWidget {
  const JarvisHome({super.key});
  @override State<JarvisHome> createState() => _JarvisHomeState();
}

class _JarvisHomeState extends State<JarvisHome> {
  static const channel = MethodChannel('jarvis.voice');
  String status = 'READY';
  String detail = 'Wake engine is stopped';
  bool running = false;
  final commands = <String>[];

  @override
  void initState() {
    super.initState();
    channel.setMethodCallHandler((call) async {
      if (!mounted) return;
      if (call.method == 'status') {
        final map = Map<String, dynamic>.from(call.arguments as Map);
        setState(() {
          status = (map['status'] ?? 'READY').toString();
          detail = (map['detail'] ?? '').toString();
          running = map['running'] == true;
        });
      } else if (call.method == 'command') {
        final text = (call.arguments ?? '').toString();
        setState(() {
          commands.insert(0, text);
          if (commands.length > 8) commands.removeLast();
          status = 'EXECUTING';
          detail = text;
        });
      }
    });
  }

  Future<void> start() async {
    try { await channel.invokeMethod('start'); }
    on PlatformException catch (e) {
      setState(() { status = 'ERROR'; detail = e.message ?? 'Start failed'; });
    }
  }

  Future<void> stop() async {
    await channel.invokeMethod('stop');
    if (!mounted) return;
    setState(() { running = false; status = 'READY'; detail = 'Wake engine stopped'; });
  }

  Future<void> manual() async {
    try { await channel.invokeMethod('manual'); }
    on PlatformException catch (e) {
      setState(() { status = 'ERROR'; detail = e.message ?? 'Manual mode failed'; });
    }
  }

  @override
  Widget build(BuildContext context) {
    final active = running && status != 'ERROR';
    return Scaffold(
      body: SafeArea(
        child: LayoutBuilder(builder: (context, c) {
          final wide = c.maxWidth >= 760;
          final left = _mainCard(active);
          final right = _side();
          return Padding(
            padding: const EdgeInsets.all(24),
            child: wide
                ? Row(children: [Expanded(flex: 6, child: left), const SizedBox(width: 24), Expanded(flex: 4, child: right)])
                : ListView(children: [left, const SizedBox(height: 20), right]),
          );
        }),
      ),
    );
  }

  Widget _mainCard(bool active) => Card(
    color: const Color(0xFF0B111A),
    child: Padding(
      padding: const EdgeInsets.all(28),
      child: Column(mainAxisAlignment: MainAxisAlignment.center, children: [
        _header(),
        const SizedBox(height: 32),
        AnimatedContainer(
          duration: const Duration(milliseconds: 350),
          width: active ? 230 : 190,
          height: active ? 230 : 190,
          decoration: BoxDecoration(
            shape: BoxShape.circle,
            border: Border.all(width: 2, color: active ? const Color(0xFF55D6FF) : Colors.white24),
            boxShadow: active ? [const BoxShadow(color: Color(0x6655D6FF), blurRadius: 45, spreadRadius: 8)] : null,
          ),
          child: Icon(active ? Icons.graphic_eq : Icons.mic_none_rounded,
              size: 72, color: active ? const Color(0xFF55D6FF) : Colors.white54),
        ),
        const SizedBox(height: 28),
        Text(status, style: const TextStyle(fontSize: 30, letterSpacing: 4, fontWeight: FontWeight.w800)),
        const SizedBox(height: 8),
        Text(detail, textAlign: TextAlign.center, style: const TextStyle(color: Colors.white54)),
        const SizedBox(height: 28),
        FilledButton.icon(
          onPressed: running ? stop : start,
          icon: Icon(running ? Icons.stop_rounded : Icons.play_arrow_rounded),
          label: Text(running ? 'STOP WAKE ENGINE' : 'START WAKE ENGINE'),
        ),
        const SizedBox(height: 10),
        OutlinedButton.icon(
          onPressed: manual,
          icon: const Icon(Icons.keyboard_voice_rounded),
          label: const Text('MANUAL COMMAND'),
        ),
      ]),
    ),
  );

  Widget _header() => Row(children: [
    const Icon(Icons.auto_awesome, size: 28, color: Color(0xFF55D6FF)),
    const SizedBox(width: 10),
    const Text('JARVIS', style: TextStyle(fontSize: 25, fontWeight: FontWeight.w800)),
    const Spacer(),
    _pill('MIC', running),
    const SizedBox(width: 8),
    _pill('WAKE', running),
  ]);

  Widget _side() => Column(children: [
    _card('WAKE PHRASES', const ['Hey Jarvis', 'Hi Jarvis', 'Hii Jarvis', 'Hello Jarvis', 'Jarvis']),
    const SizedBox(height: 14),
    _card('ACTIVITY', commands.isEmpty ? const ['No commands yet'] : commands),
    const SizedBox(height: 14),
    const Text('For long-running background voice, set JARVIS battery usage to unrestricted.',
        style: TextStyle(color: Colors.white38, fontSize: 12)),
  ]);

  Widget _card(String title, List<String> rows) => Card(
    color: const Color(0xFF0B111A),
    child: Padding(
      padding: const EdgeInsets.all(18),
      child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
        Text(title, style: const TextStyle(letterSpacing: 1.5, fontWeight: FontWeight.bold)),
        const SizedBox(height: 12),
        for (final row in rows) Padding(
          padding: const EdgeInsets.symmetric(vertical: 5),
          child: Row(children: [
            const Icon(Icons.chevron_right_rounded, size: 16, color: Colors.white38),
            const SizedBox(width: 5),
            Expanded(child: Text(row, style: const TextStyle(color: Colors.white70))),
          ]),
        ),
      ]),
    ),
  );

  Widget _pill(String label, bool on) => Container(
    padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 6),
    decoration: BoxDecoration(
      borderRadius: BorderRadius.circular(99),
      border: Border.all(color: on ? const Color(0xFF55D6FF) : Colors.white24),
    ),
    child: Text(label, style: TextStyle(fontSize: 11, color: on ? const Color(0xFF55D6FF) : Colors.white54)),
  );
}
