package br.com.vox.audio;
import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.media.*;
import android.media.audiofx.AcousticEchoCanceler;
import android.media.audiofx.NoiseSuppressor;
import android.media.audiofx.AutomaticGainControl;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.*;
import java.util.ArrayList;
import java.util.Locale;

public final class MainActivity extends Activity {
 private AudioManager manager;
 private Spinner input,output,effect,latencyMode;
 private TextView status,route,level,delayLabel,gainLabel,protectionLabel,gateLabel,latencyLabel;
 private CheckBox antiBox,gateBox,aecBox,nsBox;
 private volatile boolean anti=true,gateEnabled=true,aecEnabled=true,nsEnabled=true;
 private volatile int gateDb=-42;
 private ProgressBar meter;
 private Button test,live,stop;
 private final ArrayList<AudioDeviceInfo> inputs=new ArrayList<>(),outputs=new ArrayList<>();
 private final Handler main=new Handler(Looper.getMainLooper());
 private volatile boolean running;
 private volatile int fx=2,delayMs,gainPercent=10;
 private Thread worker;
 private AudioRecord record;
 private AudioTrack track;
 private final Object lock=new Object();
 private boolean resumeLive,callbackRegistered;
 private final AudioDeviceCallback devices=new AudioDeviceCallback(){
 @Override public void onAudioDevicesAdded(AudioDeviceInfo[] d){deviceChange();}
 @Override public void onAudioDevicesRemoved(AudioDeviceInfo[] d){deviceChange();}
 };
 @Override public void onCreate(Bundle state){
 super.onCreate(state);manager=getSystemService(AudioManager.class);
 ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(0xff121215);
 LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(20),dp(34),dp(20),dp(32));scroll.addView(root);setContentView(scroll);
 label(root,"VOX",36).setTextColor(0xffddd3eb);
 label(root,"ÁUDIO AO VIVO / DIAGNÓSTICO",12);
 status=label(root,"Parado. Nenhum áudio está sendo transmitido.",15);
 label(root,"MICROFONE",13);input=spinner(root);
 label(root,"SAÍDA DE ÁUDIO (somente transmissão)",13);output=spinner(root);
 button(root,"Atualizar dispositivos",v->{if(worker==null)refresh();});
 route=label(root,"Rota real: ainda não testada",14);
 level=label(root,"Nível: — dBFS",15);
 meter=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);meter.setMax(60);root.addView(meter,new LinearLayout.LayoutParams(-1,dp(22)));
 test=button(root,"Testar microfone (sem reproduzir)",v->requestStart(false));
 label(root,"EFEITO DE VOZ",13);effect=spinner(root);
 effect.setAdapter(adapter(Dsp.NAMES));
 final TextView voiceDescription=label(root,Dsp.DESCRIPTIONS[2],13);
 effect.setSelection(2);
 effect.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onNothingSelected(AdapterView<?> p){}public void onItemSelected(AdapterView<?> p,View v,int n,long id){fx=n;voiceDescription.setText(Dsp.DESCRIPTIONS[n]);}});
 gainLabel=label(root,"Volume da transmissão: 10%",14);SeekBar gain=new SeekBar(this);gain.setMax(200);gain.setProgress(10);root.addView(gain);gain.setOnSeekBarChangeListener(listener(n->{gainPercent=n;gainLabel.setText("Volume da transmissão: "+n+"%");}));
 label(root,"Acima de 100%: amplificação digital (até +6 dB). Pode provocar microfonia; aumente aos poucos. O limitador continua ativo.",12);
 label(root,"MODO DE LATÊNCIA",13);
 latencyMode=spinner(root);latencyMode.setAdapter(adapter(new String[]{"Rápido / menor atraso","Qualidade / estável"}));latencyMode.setSelection(0);
 latencyLabel=label(root,"Buffers: serão exibidos durante a transmissão.",13);
 delayLabel=label(root,"Atraso intencional: 0 ms",14);SeekBar delay=new SeekBar(this);delay.setMax(5000);root.addView(delay);delay.setOnSeekBarChangeListener(listener(n->{delayMs=n;delayLabel.setText("Atraso intencional: "+delayMs+" ms");}));
 LinearLayout shortcuts=new LinearLayout(this);root.addView(shortcuts);
 for(int ms:new int[]{0,150,500,1500}){Button b=new Button(this);b.setAllCaps(false);b.setText(ms+" ms");b.setOnClickListener(v->delay.setProgress(ms));shortcuts.addView(b,new LinearLayout.LayoutParams(0,-2,1));}
 label(root,"0 ms = sem atraso adicionado. O modo rápido reduz buffers e a janela vocal; não elimina a latência da caixa Bluetooth. Troque o modo com a transmissão parada.",12);
 label(root,"PROTEÇÃO DE ÁUDIO",16);
 antiBox=check(root,"Antimicrofonia automática (filtros + redução + parada)",true,v->anti=v);
 gateBox=check(root,"Noise Gate (reduzir som entre falas)",true,v->gateEnabled=v);
 gateLabel=label(root,"Limiar do Noise Gate: -42 dBFS",14);
 SeekBar gateControl=new SeekBar(this);gateControl.setMax(40);gateControl.setProgress(18);root.addView(gateControl);
 gateControl.setOnSeekBarChangeListener(listener(n->{gateDb=n-60;gateLabel.setText("Limiar do Noise Gate: "+gateDb+" dBFS");}));
 aecBox=check(root,"Cancelamento de eco Android (experimental)",true,v->aecEnabled=v);
 nsBox=check(root,"Supressão de ruído Android",true,v->nsEnabled=v);
 protectionLabel=label(root,"Proteção: pronta. AEC depende do dispositivo e da rota.",13);
 label(root,"Comece com a caixa no volume mínimo, use o microfone perto da boca. Se o gate cortar a fala, diminua o limiar. AEC e redução de ruído são aplicados ao iniciar.",12);
 live=button(root,"Iniciar transmissão ao vivo",v->requestStart(true));
 stop=button(root,"PARAR / EMERGÊNCIA",v->stopAudio("Interrompido."));stop.setTextColor(0xffffb4b4);stop.setEnabled(false);
 label(root,"Teste primeiro sem reprodução. Fale próximo ao microfone e confira a rota real. Ao transmitir, mantenha a caixa distante e comece com volume baixo. Se houver microfonia, pare imediatamente.",13);
 refresh();manager.registerAudioDeviceCallback(devices,main);callbackRegistered=true;
 }
 private int dp(int n){return (int)(getResources().getDisplayMetrics().density*n+.5f);}
 private TextView label(LinearLayout p,String s,int size){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(0xffe0dfe4);t.setPadding(0,dp(9),0,dp(5));p.addView(t);return t;}
 private Button button(LinearLayout p,String s,View.OnClickListener c){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setOnClickListener(c);p.addView(b,new LinearLayout.LayoutParams(-1,-2));return b;}
 interface BoolChange{void change(boolean b);}
 private CheckBox check(LinearLayout p,String s,boolean checked,BoolChange c){CheckBox b=new CheckBox(this);b.setText(s);b.setChecked(checked);b.setOnCheckedChangeListener((v,x)->c.change(x));p.addView(b);return b;}
 private Spinner spinner(LinearLayout p){Spinner s=new Spinner(this);p.addView(s,new LinearLayout.LayoutParams(-1,dp(48)));return s;}
 private ArrayAdapter<String> adapter(String[] a){ArrayAdapter<String> x=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,a);x.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);return x;}
 interface IntChange{void change(int n);}
 private SeekBar.OnSeekBarChangeListener listener(IntChange c){return new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar b,int n,boolean u){c.change(n);}public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}};}
 private static String type(AudioDeviceInfo d){switch(d.getType()){
 case AudioDeviceInfo.TYPE_BUILTIN_MIC:return "Microfone interno";
 case AudioDeviceInfo.TYPE_WIRED_HEADSET:return "Fone P2 com microfone";
 case AudioDeviceInfo.TYPE_WIRED_HEADPHONES:return "Fone P2 (saída)";
 case AudioDeviceInfo.TYPE_USB_DEVICE:case AudioDeviceInfo.TYPE_USB_HEADSET:return "USB";
 case AudioDeviceInfo.TYPE_BLUETOOTH_SCO:return "Bluetooth chamadas";
 case AudioDeviceInfo.TYPE_BLUETOOTH_A2DP:return "Bluetooth A2DP";
 case AudioDeviceInfo.TYPE_BUILTIN_SPEAKER:return "Alto-falante interno";
 default:return "Tipo "+d.getType();}}
 private static String describe(AudioDeviceInfo d){return d==null?"não confirmado":type(d)+" · "+d.getProductName()+" ["+d.getId()+"]";}
 private AudioDeviceInfo selected(Spinner s,ArrayList<AudioDeviceInfo> a){int p=s.getSelectedItemPosition();return p>0&&p<=a.size()?a.get(p-1):null;}
 private void refresh(){refreshOne(input,inputs,AudioManager.GET_DEVICES_INPUTS);refreshOne(output,outputs,AudioManager.GET_DEVICES_OUTPUTS);}
 private void refreshOne(Spinner s,ArrayList<AudioDeviceInfo> a,int flag){AudioDeviceInfo prev=selected(s,a);a.clear();ArrayList<String> names=new ArrayList<>();names.add("Automático (Android)");int sel=0;for(AudioDeviceInfo d:manager.getDevices(flag)){a.add(d);names.add(describe(d));if(prev!=null&&d.getId()==prev.getId())sel=a.size();}s.setAdapter(adapter(names.toArray(new String[0])));s.setSelection(sel);}
 private void deviceChange(){if(running)stopAudio("Dispositivos alterados. Transmissão interrompida por segurança.");refresh();}
 private void requestStart(boolean play){if(running||worker!=null)return;if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){resumeLive=play;requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},5);return;}startAudio(play);}
 @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){super.onRequestPermissionsResult(r,p,g);if(r==5&&g.length>0&&g[0]==PackageManager.PERMISSION_GRANTED)startAudio(resumeLive);else status.setText("Permissão do microfone não concedida.");}
 private void controls(boolean active){input.setEnabled(!active);output.setEnabled(!active);test.setEnabled(!active);live.setEnabled(!active);stop.setEnabled(active);aecBox.setEnabled(!active);nsBox.setEnabled(!active);latencyMode.setEnabled(!active);}
 private void startAudio(boolean play){if(worker!=null)return;AudioDeviceInfo in=selected(input,inputs),out=selected(output,outputs);if(play&&out==null){status.setText("Selecione explicitamente a caixa de som ou fone de saída.");return;}running=true;controls(true);status.setText(play?"Abrindo transmissão…":"Abrindo teste silencioso…");boolean fast=latencyMode.getSelectedItemPosition()==0;worker=new Thread(()->audioLoop(play,in,out,fast),"vox-audio");worker.start();}
 private void audioLoop(boolean play,AudioDeviceInfo in,AudioDeviceInfo out,boolean fast){
 AudioRecord r=null;AudioTrack t=null;String failure=null;
 AcousticEchoCanceler aec=null;NoiseSuppressor ns=null;AutomaticGainControl agc=null;
 String aecState="desligado",nsState="desligado",agcState="não alterado";
 try{
 android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_AUDIO);
 int rate=48000,block=fast?240:480;int rb=AudioRecord.getMinBufferSize(rate,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT),tb=AudioTrack.getMinBufferSize(rate,AudioFormat.CHANNEL_OUT_MONO,AudioFormat.ENCODING_PCM_16BIT);
 if(rb<=0||(play&&tb<=0))throw new IllegalStateException("Formato de áudio não disponível");
 r=new AudioRecord.Builder().setAudioSource(MediaRecorder.AudioSource.MIC).setAudioFormat(new AudioFormat.Builder().setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_IN_MONO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build()).setBufferSizeInBytes(Math.max(rb*(fast?1:2),block*4)).build();
 if(r.getState()!=AudioRecord.STATE_INITIALIZED)throw new IllegalStateException("Falha ao inicializar microfone");
 if(in!=null&&!r.setPreferredDevice(in))throw new IllegalStateException("Android recusou o microfone selecionado");
 if(play){
  if(aecEnabled){aecState="indisponível";try{if(AcousticEchoCanceler.isAvailable()){aec=AcousticEchoCanceler.create(r.getAudioSessionId());if(aec!=null){aec.setEnabled(true);aecState=aec.getEnabled()?"ativo (eficácia não confirmada)":"não ativado";}}}catch(Exception ignored){aecState="falha de ativação";}}
  if(nsEnabled){nsState="indisponível";try{if(NoiseSuppressor.isAvailable()){ns=NoiseSuppressor.create(r.getAudioSessionId());if(ns!=null){ns.setEnabled(true);nsState=ns.getEnabled()?"ativo":"não ativado";}}}catch(Exception ignored){nsState="falha de ativação";}}
  try{if(AutomaticGainControl.isAvailable()){agc=AutomaticGainControl.create(r.getAudioSessionId());if(agc!=null){agc.setEnabled(false);agcState=agc.getEnabled()?"ativo":"desativado";}}}catch(Exception ignored){}
 }
 final String processing="AEC: "+aecState+" | Ruído: "+nsState+" | AGC: "+agcState;
 main.post(()->{if(running)protectionLabel.setText(processing);});
 short[] data=new short[block],silence=new short[block];Dsp dsp=new Dsp(rate,fast);FeedbackGuard guard=new FeedbackGuard(rate);
 if(play){t=new AudioTrack.Builder().setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()).setAudioFormat(new AudioFormat.Builder().setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build()).setTransferMode(AudioTrack.MODE_STREAM).setPerformanceMode(fast?AudioTrack.PERFORMANCE_MODE_LOW_LATENCY:AudioTrack.PERFORMANCE_MODE_NONE).setBufferSizeInBytes(Math.max(tb*2,block*8)).build();
 if(t.getState()!=AudioTrack.STATE_INITIALIZED||!t.setPreferredDevice(out))throw new IllegalStateException("Android recusou a saída selecionada");
 if(fast)t.setBufferSizeInFrames(Math.max(tb/2,block*2));
 }
 synchronized(lock){if(!running)return;record=r;track=t;if(t!=null){t.setVolume(0);t.play();}r.startRecording();}
 long start=android.os.SystemClock.elapsedRealtime(),last=0,lastTune=start;boolean confirmed=false;
 int underruns=0;

 while(running){
 int n=r.read(data,0,block,AudioRecord.READ_BLOCKING);if(n<=0){if(!running)break;throw new IllegalStateException("Erro de captura: "+n);}
 AudioDeviceInfo ai=r.getRoutedDevice(),ao=t==null?null:t.getRoutedDevice();
 boolean correct=ai!=null&&(in==null||in.getId()==ai.getId())&&(!play||(ao!=null&&ao.getId()==out.getId()));
 long now=android.os.SystemClock.elapsedRealtime();
 if(!correct){if(confirmed||now-start>2000)throw new IllegalStateException("Rota não corresponde à seleção. Entrada: "+describe(ai)+"; saída: "+describe(ao));if(t!=null)t.write(silence,0,n,AudioTrack.WRITE_BLOCKING);continue;}
 if(!confirmed){confirmed=true;if(t!=null){underruns=t.getUnderrunCount();t.setVolume(1);}}
 double sum=0;for(int i=0;i<n;i++){double x=data[i]/32768.0;sum+=x*x;}double db=20*Math.log10(Math.max(1e-6,Math.sqrt(sum/n)));
 if(now-last>100){last=now;final String rt="Entrada real: "+describe(ai)+(play?"\nSaída real: "+describe(ao):"\nSaída: desativada");final int m=Math.max(0,Math.min(60,(int)(db+60)));main.post(()->{if(running){route.setText(rt);status.setText(play?"Transmitindo ao vivo":"Teste silencioso em andamento");level.setText(String.format(Locale.US,"Nível: %.1f dBFS",db));meter.setProgress(m);}});}
 if(t!=null){
 if(now-lastTune>=1000){
  lastTune=now;int count=t.getUnderrunCount();
  if(fast&&count>underruns){int size=t.getBufferSizeInFrames();int capacity=t.getBufferCapacityInFrames();if(size<capacity)t.setBufferSizeInFrames(Math.min(capacity,size+block));}
  underruns=count;
  final String info=String.format(Locale.US,"Modo: %s | Saída rápida: %s | Buffer captura: %.1f ms | Buffer saída: %.1f ms | Falhas: %d (não é latência total)",fast?"rápido":"qualidade",t.getPerformanceMode()==AudioTrack.PERFORMANCE_MODE_LOW_LATENCY?"sim":"não",1000.0*r.getBufferSizeInFrames()/rate,1000.0*t.getBufferSizeInFrames()/rate,count);
  main.post(()->{if(running)latencyLabel.setText(info);});
 }
 guard.input(data,n,anti,gateEnabled,gateDb);
 dsp.process(data,n,fx,delayMs,gainPercent);
 guard.output(data,n,anti);
 if(guard.tripped()){t.setVolume(0);t.pause();t.flush();throw new IllegalStateException("Proteção: provável microfonia ou saturação persistente. Reduza o volume e reinicie.");}
 if(now==last){final String detail=processing+(anti?" | Proteção ativa":" | Proteção desativada")+(guard.frequency()>0&&anti?String.format(Locale.US," | Filtro: %.0f Hz | Ganho: %.0f%%",guard.frequency(),guard.attenuation()*100):"");main.post(()->{if(running)protectionLabel.setText(detail);});}
 int written=0;while(running&&written<n){int k=t.write(data,written,n-written,AudioTrack.WRITE_BLOCKING);if(k<=0)throw new IllegalStateException("Erro de reprodução: "+k);written+=k;}}
 }
 }catch(Exception e){if(running)failure=e.getMessage()==null?e.toString():e.getMessage();}
 finally{running=false;if(aec!=null)try{aec.release();}catch(Exception ignored){}if(ns!=null)try{ns.release();}catch(Exception ignored){}if(agc!=null)try{agc.release();}catch(Exception ignored){}synchronized(lock){record=null;track=null;if(t!=null){try{t.pause();t.flush();}catch(Exception ignored){}t.release();}if(r!=null){try{r.stop();}catch(Exception ignored){}r.release();}}final String error=failure;main.post(()->{worker=null;controls(false);meter.setProgress(0);if(error!=null)status.setText("Erro: "+error);else if(status.getText().toString().contains("andamento")||status.getText().toString().contains("Transmitindo"))status.setText("Interrompido.");});}
 }
 private void stopAudio(String msg){running=false;status.setText(msg);meter.setProgress(0);synchronized(lock){if(track!=null){try{track.setVolume(0);track.pause();track.flush();}catch(Exception ignored){}}if(record!=null){try{record.stop();}catch(Exception ignored){}}}}
 @Override protected void onStop(){stopAudio("Interrompido ao sair da tela.");super.onStop();}
 @Override protected void onDestroy(){if(callbackRegistered)manager.unregisterAudioDeviceCallback(devices);stopAudio("Encerrado.");super.onDestroy();}
}
