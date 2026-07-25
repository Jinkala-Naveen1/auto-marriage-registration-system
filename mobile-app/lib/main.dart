import 'dart:convert';
import 'package:flutter/material.dart';
import 'package:http/http.dart' as http;

void main() => runApp(const MarriageRegistrationApp());

class MarriageRegistrationApp extends StatelessWidget {
  const MarriageRegistrationApp({super.key, this.offlineDemo = false});
  final bool offlineDemo;
  @override
  Widget build(BuildContext context) => MaterialApp(
        title: 'Marriage Registration',
        debugShowCheckedModeBanner: false,
        theme: ThemeData(colorSchemeSeed: const Color(0xff6750a4), useMaterial3: true),
        home: LoginScreen(api: ApiClient(), offlineDemo: offlineDemo),
      );
}

class ApiClient {
  ApiClient({this.baseUrl = const String.fromEnvironment('API_URL', defaultValue: 'http://10.0.2.2:8080/api')});
  final String baseUrl;
  String? token;

  Future<Map<String, dynamic>> login(String mobile, String otp) async {
    final response = await http.post(Uri.parse('$baseUrl/auth/verify-otp'),
        headers: {'Content-Type': 'application/json'},
        body: jsonEncode({'mobileNumber': mobile, 'otp': otp}));
    return _map(response);
  }

  Future<List<dynamic>> applications(String role) async {
    final path = role == 'REGISTRAR' ? '/registrar/applications' : '/applications/mine';
    final response = await http.get(Uri.parse('$baseUrl$path'), headers: _headers);
    if (response.statusCode >= 400) throw Exception(_message(response));
    return jsonDecode(response.body) as List<dynamic>;
  }

  Future<Map<String, dynamic>> create(Map<String, dynamic> body) async =>
      _map(await http.post(Uri.parse('$baseUrl/applications'), headers: _headers, body: jsonEncode(body)));

  Future<Map<String, dynamic>> submit(String id) async =>
      _map(await http.post(Uri.parse('$baseUrl/applications/$id/submit'), headers: _headers, body: '{}'));

  Future<Map<String, dynamic>> decide(String id, String action, [String reason = '']) async => _map(
      await http.post(Uri.parse('$baseUrl/registrar/applications/$id/$action'),
          headers: _headers, body: jsonEncode({'reason': reason})));

  Map<String, String> get _headers =>
      {'Content-Type': 'application/json', if (token != null) 'Authorization': 'Bearer $token'};
  Map<String, dynamic> _map(http.Response response) {
    final body = jsonDecode(response.body) as Map<String, dynamic>;
    if (response.statusCode >= 400) throw Exception(body['message'] ?? 'Request failed');
    return body;
  }
  String _message(http.Response response) {
    try { return (jsonDecode(response.body) as Map)['message'].toString(); } catch (_) { return 'Request failed'; }
  }
}

class LoginScreen extends StatefulWidget {
  const LoginScreen({super.key, required this.api, required this.offlineDemo});
  final ApiClient api;
  final bool offlineDemo;
  @override State<LoginScreen> createState() => _LoginScreenState();
}

class _LoginScreenState extends State<LoginScreen> {
  final mobile = TextEditingController();
  final otp = TextEditingController(text: '123456');
  bool otpStep = false, busy = false;
  String? error;
  @override
  Widget build(BuildContext context) => Scaffold(
        body: SafeArea(
          child: Center(
            child: SingleChildScrollView(
              padding: const EdgeInsets.all(24),
              child: ConstrainedBox(
                constraints: const BoxConstraints(maxWidth: 480),
                child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
                  const Icon(Icons.how_to_reg, size: 72),
                  const SizedBox(height: 16),
                  Text('Marriage Registration', style: Theme.of(context).textTheme.headlineMedium, textAlign: TextAlign.center),
                  const SizedBox(height: 8),
                  const Text('Citizen and registrar prototype', textAlign: TextAlign.center),
                  const SizedBox(height: 32),
                  TextField(key: const Key('mobile'), controller: mobile, keyboardType: TextInputType.phone,
                      decoration: const InputDecoration(labelText: 'Mobile number', prefixText: '+91 ', border: OutlineInputBorder())),
                  if (otpStep) ...[
                    const SizedBox(height: 16),
                    TextField(key: const Key('otp'), controller: otp, keyboardType: TextInputType.number,
                        decoration: const InputDecoration(labelText: 'OTP', helperText: 'Development OTP: 123456', border: OutlineInputBorder())),
                  ],
                  if (error != null) Padding(padding: const EdgeInsets.only(top: 12), child: Text(error!, style: TextStyle(color: Theme.of(context).colorScheme.error))),
                  const SizedBox(height: 20),
                  FilledButton(onPressed: busy ? null : _continue, child: Text(otpStep ? 'Verify OTP' : 'Continue')),
                ]),
              ),
            ),
          ),
        ),
      );

  Future<void> _continue() async {
    if (!RegExp(r'^\d{10}$').hasMatch(mobile.text)) {
      setState(() => error = 'Enter a valid 10-digit mobile number'); return;
    }
    if (!otpStep) { setState(() { otpStep = true; error = null; }); return; }
    setState(() { busy = true; error = null; });
    try {
      final session = widget.offlineDemo
          ? {'role': mobile.text == '9000000000' ? 'REGISTRAR' : 'CITIZEN', 'token': 'demo'}
          : await widget.api.login(mobile.text, otp.text);
      widget.api.token = session['token'] as String;
      if (!mounted) return;
      Navigator.of(context).pushReplacement(MaterialPageRoute(builder: (_) =>
          HomeScreen(api: widget.api, role: session['role'] as String, offlineDemo: widget.offlineDemo)));
    } catch (e) { setState(() => error = e.toString().replaceFirst('Exception: ', '')); }
    finally { if (mounted) setState(() => busy = false); }
  }
}

class HomeScreen extends StatefulWidget {
  const HomeScreen({super.key, required this.api, required this.role, required this.offlineDemo});
  final ApiClient api; final String role; final bool offlineDemo;
  @override State<HomeScreen> createState() => _HomeScreenState();
}

class _HomeScreenState extends State<HomeScreen> {
  List<dynamic> items = []; String? error; bool loading = true;
  @override void initState() { super.initState(); _load(); }
  Future<void> _load() async {
    if (widget.offlineDemo) { setState(() { items = []; loading = false; }); return; }
    try { final data = await widget.api.applications(widget.role); if (mounted) setState(() { items=data; loading=false; }); }
    catch(e) { if(mounted) setState(() { error=e.toString(); loading=false; }); }
  }
  @override Widget build(BuildContext context) => Scaffold(
    appBar: AppBar(title: Text(widget.role == 'REGISTRAR' ? 'Registrar work queue' : 'My applications')),
    floatingActionButton: widget.role == 'CITIZEN' ? FloatingActionButton.extended(
      onPressed: () async { await Navigator.push(context, MaterialPageRoute(builder: (_) => ApplicationForm(api: widget.api))); _load(); },
      icon: const Icon(Icons.add), label: const Text('Start new application')) : null,
    body: RefreshIndicator(onRefresh: _load, child: ListView(padding: const EdgeInsets.all(16), children: [
      if (loading) const Center(child: CircularProgressIndicator()),
      if (error != null) Card(child: ListTile(leading: const Icon(Icons.error), title: Text(error!))),
      if (!loading && items.isEmpty) Card(child: Padding(padding: const EdgeInsets.all(24),
        child: Text(widget.role == 'REGISTRAR' ? 'No submitted applications.' : 'No applications yet. Start a new application.'))),
      ...items.map((raw) { final a=raw as Map<String,dynamic>; return Card(child: ListTile(
        title: Text('${a['brideName'] ?? 'Bride'} & ${a['groomName'] ?? 'Groom'}'),
        subtitle: Text('${a['applicationNumber']} • ${a['status']}'),
        trailing: widget.role=='REGISTRAR' ? PopupMenuButton<String>(
          onSelected: (action) async { await widget.api.decide(a['id'] as String,action,action=='request-correction'?'Please correct submitted details':'Application did not meet requirements'); _load(); },
          itemBuilder: (_) => const [
            PopupMenuItem(value:'approve',child:Text('Approve draft')),
            PopupMenuItem(value:'request-correction',child:Text('Request correction')),
            PopupMenuItem(value:'reject',child:Text('Reject')),
          ]) : a['status']=='DRAFT'||a['status']=='CORRECTION_REQUESTED'
              ? IconButton(icon:const Icon(Icons.send),tooltip:'Submit',onPressed:() async { await widget.api.submit(a['id'] as String); _load(); }) : null,
      )); }),
      const SizedBox(height: 88),
    ])),
  );
}

class ApplicationForm extends StatefulWidget {
  const ApplicationForm({super.key, required this.api}); final ApiClient api;
  @override State<ApplicationForm> createState()=>_ApplicationFormState();
}
class _ApplicationFormState extends State<ApplicationForm> {
  final form=GlobalKey<FormState>();
  final bride=TextEditingController(), groom=TextEditingController(), venue=TextEditingController(text:'Hyderabad'), address=TextEditingController(text:'Telangana');
  bool busy=false; String? error;
  @override Widget build(BuildContext context)=>Scaffold(appBar:AppBar(title:const Text('New application')),
    body:Form(key:form,child:ListView(padding:const EdgeInsets.all(16),children:[
      _field(bride,'Bride full name'), _field(groom,'Groom full name'), _field(venue,'Marriage venue'), _field(address,'Address'),
      const Card(child:ListTile(leading:Icon(Icons.people),title:Text('Witnesses'),subtitle:Text('Two sample witnesses will be included in this MVP form.'))),
      const Card(child:ListTile(leading:Icon(Icons.description),title:Text('Required documents'),subtitle:Text('Bride ID, groom ID, witness ID, and marriage photo are marked for prototype submission.'))),
      if(error!=null) Text(error!,style:TextStyle(color:Theme.of(context).colorScheme.error)),
      const SizedBox(height:16), FilledButton.icon(onPressed:busy?null:_save,icon:const Icon(Icons.save),label:const Text('Save draft')),
    ])));
  Widget _field(TextEditingController c,String label)=>Padding(padding:const EdgeInsets.only(bottom:12),child:TextFormField(
    controller:c,decoration:InputDecoration(labelText:label,border:const OutlineInputBorder()),
    validator:(v)=>v==null||v.trim().isEmpty?'Required':null));
  Future<void> _save() async {
    if(!form.currentState!.validate())return; setState(()=>busy=true);
    try {
      await widget.api.create({
        'brideName':bride.text,'brideDateOfBirth':'1998-01-01','groomName':groom.text,'groomDateOfBirth':'1996-01-01',
        'marriageDate':DateTime.now().subtract(const Duration(days:1)).toIso8601String().substring(0,10),
        'venue':venue.text,'address':address.text,
        'witnesses':[{'name':'Witness One','mobileNumber':'9111111111','address':address.text},{'name':'Witness Two','mobileNumber':'9222222222','address':address.text}],
        'documentTypes':['BRIDE_ID','GROOM_ID','WITNESS_ID','MARRIAGE_PHOTO']
      });
      if(mounted)Navigator.pop(context);
    }catch(e){setState(()=>error=e.toString().replaceFirst('Exception: ',''));}
    finally{if(mounted)setState(()=>busy=false);}
  }
}
