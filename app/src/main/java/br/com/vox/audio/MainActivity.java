package br.com.vox.audio;
import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.media.*;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.*;
import java.util.ArrayList;
import java.util.Locale;

public final class MainActivity extends Activity {
 private AudioManager manager;
 private Spinner input,output,effect;
 private TextView status,route,level,delayLabel,gainLabel;
 private ProgressBar meter;
 private Button test,live,stop;
 private final ArrayList<AudioDeviceInfo> inputs=new ArrayList<>(),outputs=new ArrayList<>();
 private final Handler main=new Handler(Looper.getMainLooper());
 private volatile boolean running;
 private volatile int fx,delayMs,gainPercent=15;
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
 effect.setAdapter(adapter(new String[]{"Natural","Rádio","Entidade (modulação)","Espectral (eco)"}));
 effect.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onNothingSelected(AdapterView<?> p){}public void onItemSelected(AdapterView<?> p,View v,int n,long id){fx=n;}});
 gainLabel=label(root,"Volume da transmissão: 15%",14);SeekBar gain=new SeekBar(this);gain.setMax(100);gain.setProgress(15);root.addView(gain);gain.setOnSeekBarChangeListener(listener(n->{gainPercent=n;gainLabel.setText("Volume da transmissão: "+n+"%");}));
 delayLabel=label(root,"Atraso intencional: 0 ms",14);SeekBar delay=new SeekBar(this);delay.setMax(100);root.addView(delay);delay.setOnSeekBarChangeListener(listener(n->{delayMs=n*50;delayLabel.setText("Atraso intencional: "+delayMs+" ms");}));
 label(root,"0 ms = sem atraso adicionado. Bluetooth e processamento ainda têm latência.",12);
 live=button(root,"Iniciar transmissão ao vivo",v->requestStart(true));
 stop=button(root,"PARAR / EMERGÊNCIA",v->stopAudio("Interrompido."));stop.setTextColor(0xffffb4b4);stop.setEnabled(false);
 label(root,"Teste primeiro sem reprodução. Fale próximo ao microfone e confira a rota real. Ao transmitir, mantenha a caixa distante e comece com volume baixo. Se houver microfonia, pare imediatamente.",13);
 refresh();manager.registerAudioDeviceCallback(devices,main);callbackRegistered=true;
 }
 private int dp(int n){return (int)(getResources().getDisplayMetrics().density*n+.5f);}
 private TextView label(LinearLayout p,String s,int size){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(0xffe0dfe4);t.setPadding(0,dp(9),0,dp(5));p.addView(t);return t;}
 private Button button(LinearLayout p,String s,View.OnClickListener c){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setOnClickListener(c);p.addView(b,new LinearLayout.LayoutParams(-1,-2));return b;}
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
 private void controls(boolean active){input.setEnabled(!active);output.setEnabled(!active);test.setEnabled(!active);live.setEnabled(!active);stop.setEnabled(active);}
 private void startAudio(boolean play){if(worker!=null)return;AudioDeviceInfo in=selected(input,inputs),out=selected(output,outputs);if(play&&out==null){status.setText("Selecione explicitamente a caixa de som ou fone de saída.");return;}running=true;controls(true);status.setText(play?"Abrindo transmissão…":"Abrindo teste silencioso…");worker=new Thread(()->audioLoop(play,in,out),"vox-audio");worker.start();}
 private void audioLoop(boolean play,AudioDeviceInfo in,AudioDeviceInfo out){
 AudioRecord r=null;AudioTrack t=null;String failure=null;
 try{
 android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_AUDIO);
 int rate=48000,block=480;int rb=AudioRecord.getMinBufferSize(rate,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT),tb=AudioTrack.getMinBufferSize(rate,AudioFormat.CHANNEL_OUT_MONO,AudioFormat.ENCODING_PCM_16BIT);
 if(rb<=0||(play&&tb<=0))throw new IllegalStateException("Formato de áudio não disponível");
 r=new AudioRecord.Builder().setAudioSource(MediaRecorder.AudioSource.MIC).setAudioFormat(new AudioFormat.Builder().setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_IN_MONO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build()).setBufferSizeInBytes(Math.max(rb*2,block*4)).build();
 if(r.getState()!=AudioRecord.STATE_INITIALIZED)throw new IllegalStateException("Falha ao inicializar microfone");
 if(in!=null&&!r.setPreferredDevice(in))throw new IllegalStateException("Android recusou o microfone selecionado");
 synchronized(lock){if(!running)return;record=r;r.startRecording();}
 short[] data=new short[block],silence=new short[block];Dsp dsp=new Dsp(rate);
 if(play){t=new AudioTrack.Builder().setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()).setAudioFormat(new AudioFormat.Builder().setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build()).setTransferMode(AudioTrack.MODE_STREAM).setBufferSizeInBytes(Math.max(tb*2,block*4)).build();
 if(t.getState()!=AudioTrack.STATE_INITIALIZED||!t.setPreferredDevice(out))throw new IllegalStateException("Android recusou a saída selecionada");
 synchronized(lock){if(!running)return;track=t;t.setVolume(0);t.play();}}
 long start=android.os.SystemClock.elapsedRealtime(),last=0;boolean confirmed=false;
 while(running){
 int n=r.read(data,0,block,AudioRecord.READ_BLOCKING);if(n<=0){if(!running)break;throw new IllegalStateException("Erro de captura: "+n);}
 AudioDeviceInfo ai=r.getRoutedDevice(),ao=t==null?null:t.getRoutedDevice();
 boolean correct=ai!=null&&(in==null||in.getId()==ai.getId())&&(!play||(ao!=null&&ao.getId()==out.getId()));
 long now=android.os.SystemClock.elapsedRealtime();
 if(!correct){if(confirmed||now-start>2000)throw new IllegalStateException("Rota não corresponde à seleção. Entrada: "+describe(ai)+"; saída: "+describe(ao));if(t!=null)t.write(silence,0,n,AudioTrack.WRITE_BLOCKING);continue;}
 if(!confirmed){confirmed=true;if(t!=null)t.setVolume(1);}
 double sum=0;for(int i=0;i<n;i++){double x=data[i]/32768.0;sum+=x*x;}double db=20*Math.log10(Math.max(1e-6,Math.sqrt(sum/n)));
 if(now-last>100){last=now;final String rt="Entrada real: "+describe(ai)+(play?"\nSaída real: "+describe(ao):"\nSaída: desativada");final int m=Math.max(0,Math.min(60,(int)(db+60)));main.post(()->{if(running){route.setText(rt);status.setText(play?"Transmitindo ao vivo":"Teste silencioso em andamento");level.setText(String.format(Locale.US,"Nível: %.1f dBFS",db));meter.setProgress(m);}});}
 if(t!=null){dsp.process(data,n,fx,delayMs,gainPercent);int written=0;while(running&&written<n){int k=t.write(data,written,n-written,AudioTrack.WRITE_BLOCKING);if(k<=0)throw new IllegalStateException("Erro de reprodução: "+k);written+=k;}}
 }
 }catch(Exception e){if(running)failure=e.getMessage()==null?e.toString():e.getMessage();}
 finally{running=false;synchronized(lock){record=null;track=null;if(t!=null){try{t.pause();t.flush();}catch(Exception ignored){}t.release();}if(r!=null){try{r.stop();}catch(Exception ignored){}r.release();}}final String error=failure;main.post(()->{worker=null;controls(false);meter.setProgress(0);if(error!=null)status.setText("Erro: "+error);else if(status.getText().toString().contains("andamento")||status.getText().toString().contains("Transmitindo"))status.setText("Interrompido.");});}
 }
 private void stopAudio(String msg){running=false;status.setText(msg);meter.setProgress(0);synchronized(lock){if(track!=null){try{track.setVolume(0);track.pause();track.flush();}catch(Exception ignored){}}if(record!=null){try{record.stop();}catch(Exception ignored){}}}}
 @Override protected void onStop(){stopAudio("Interrompido ao sair da tela.");super.onStop();}
 @Override protected void onDestroy(){if(callbackRegistered)manager.unregisterAudioDeviceCallback(devices);stopAudio("Encerrado.");super.onDestroy();}
}
