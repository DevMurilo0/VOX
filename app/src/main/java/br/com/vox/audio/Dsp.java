package br.com.vox.audio;

/** Streaming, bounded-memory pitch transposition using overlapping Hann-windowed delay taps.
 * Pitch and spectral envelope move together; resonance EQ is not independent formant shifting.
 * No unprocessed voice in any horror preset. Natural is the diagnostic bypass.
 */
final class Dsp {
 static final String[] NAMES={"Natural (diagnóstico)","Rádio amaldiçoado","Entidade","Espectral","Abissal","Possessão","Devorador","Oráculo profano","Sussurro do vazio","Corrompido","Morto inquieto","Colosso"};
 static final String[] DESCRIPTIONS={"Sem transformação; apenas para comparar e testar.","Transmissão distante, grave e deteriorada.","Três timbres transpostos, sem voz original; presença grave e orgânica.","Voz deslocada, distante, com reflexos curtos.","Profunda e escura, como algo vindo do subterrâneo.","Três vozes distintas sobrepostas, inquietantes.","Grave áspero, ressonante e animalesco.","Voz solene, profunda, com uma segunda presença.","Voz fina, próxima, com textura de respiração.","Voz instável, rachada, com leve oscilação.","Voz rouca, cavernosa e arrastada no timbre.","Voz muito grave, pesada, com corpo ressonante."};
 private static final int WTABLE=2048;
 private static final float[] HANN=new float[WTABLE];
 static {for(int i=0;i<WTABLE;i++)HANN[i]=(float)(.5-.5*Math.cos(2*Math.PI*i/WTABLE));}
 // main pitch, secondary pitch, third pitch; normalized weights; lowpass Hz; low warmth;
 // mid presence; soft drive; reflection mix; modulation depth. No feedback in the room effect.
 private static final class Preset {
  final double[] ratio=new double[3]; final float[] weight=new float[3];
  final float lp,warm,presence,drive,room,mod;
  Preset(double a,double b,double c,float wa,float wb,float wc,float lp,float warm,float presence,float drive,float room,float mod){
   ratio[0]=Math.pow(2,a/12);ratio[1]=Math.pow(2,b/12);ratio[2]=Math.pow(2,c/12);
   float sum=wa+wb+wc;weight[0]=wa/sum;weight[1]=wb/sum;weight[2]=wc/sum;
   this.lp=lp;this.warm=warm;this.presence=presence;this.drive=drive;this.room=room;this.mod=mod;
  }
 }
 private static final Preset[] P={
  null,
  new Preset(-3,-7,2,.88f,.12f,0,2600,.1f,.40f,.42f,.04f,.01f),
  new Preset(-5.5,-10,-2.7,.76f,.18f,.06f,6600,.26f,.20f,.13f,.025f,.001f),
  new Preset(-3,4,-8,.76f,.12f,.12f,4800,.06f,.14f,.05f,.18f,.004f),
  new Preset(-8,-12,-4,.80f,.16f,.04f,3900,.38f,.15f,.17f,.035f,.002f),
  new Preset(-4,3,-9,.56f,.25f,.19f,6200,.15f,.22f,.12f,.055f,.003f),
  new Preset(-7,-11,-3,.72f,.23f,.05f,4200,.28f,.30f,.38f,.018f,.003f),
  new Preset(-4,-8,2,.81f,.15f,.04f,5800,.23f,.16f,.09f,.11f,.001f),
  new Preset(4,-5,8,.73f,.12f,.15f,7800,-.28f,.30f,.06f,.065f,.008f),
  new Preset(-3,-8,5,.68f,.22f,.10f,4100,.05f,.27f,.30f,.025f,.028f),
  new Preset(-5,-9,-1,.81f,.15f,.04f,3200,.16f,.28f,.28f,.075f,.005f),
  new Preset(-10,-12,-5,.75f,.20f,.05f,3500,.40f,.19f,.19f,.02f,.001f)
 };
 private final int rate,grain,minDelay;
 private final float[] history,voice,room;
 private final double[] phase={.13,.41,.72};
 private int pos,vp,rp,active=-1;
 private double wetDelay,osc;
 private float prevX,hp,low,mid,filtered,smoothGain,transition=1,lastOutput;
 Dsp(int rate){this(rate,false);}
 Dsp(int rate,boolean fast){
  this.rate=rate;grain=Math.max(64,(int)(rate*(fast?.045:.085)));minDelay=Math.max(4,rate/(fast?500:200));
  voice=new float[grain+minDelay+8];history=new float[rate*5+2];room=new float[Math.max(4,rate/9+4)];
 }
 private static float read(float[] b,int write,double delay){
  double p=write-delay;if(p<0)p+=b.length;int j=(int)p;float f=(float)(p-j);
  return b[j]*(1-f)+b[(j+1)%b.length]*f;
 }
 private float shifted(int v,double ratio){
  double p=phase[v];float sum=0;
  for(int k=0;k<3;k++){
   double t=p+k/3.0;if(t>=1)t-=1;
   float w=HANN[Math.min(WTABLE-1,(int)(t*WTABLE))];
   sum+=read(voice,vp,minDelay+t*grain)*w;
  }
  p+=(1-ratio)/grain;if(p>=1)p-=1;else if(p<0)p+=1;phase[v]=p;
  return sum*(2f/3);
 }
 private float echoTap(int ms){return read(room,rp,Math.min(room.length-2,rate*ms/1000.0));}
 void process(short[] samples,int n,int effect,int delayMs,int gain){
  effect=Math.max(0,Math.min(P.length-1,effect));Preset p=P[effect];
  if(active!=effect){if(active!=-1)transition=0;active=effect;}
  float target=Math.max(0,Math.min(2,gain/100f));
  int targetDelay=Math.max(0,Math.min(history.length-2,(int)(rate*(delayMs/1000f))));
  float lpa=p==null?1:(float)(1-Math.exp(-2*Math.PI*p.lp/rate));
  for(int i=0;i<n;i++){
   float x=samples[i]/32768f;
   // keep consonants and suppress rumble; direct path exists only in diagnostic mode
   hp=.9915f*(hp+x-prevX);prevX=x;voice[vp]=hp;
   float y=x;
   if(p!=null){
    osc+=2*Math.PI*.73/rate;if(osc>2*Math.PI)osc-=2*Math.PI;
    double wobble=p.mod==0?0:p.mod*Math.sin(osc);
    y=0;
    for(int v=0;v<3;v++)if(p.weight[v]>0)y+=p.weight[v]*shifted(v,p.ratio[v]*(1+wobble*(v==1?-.7:1)));
    low+=.045f*(y-low);mid+=.20f*(y-mid);
    y+=p.warm*low+p.presence*(mid-low);
    filtered+=lpa*(y-filtered);y=filtered;
    // light soft saturation, no ring modulation or hard robotic clipping
    float drive=1+p.drive*2;
    y=(float)Math.tanh(y*drive)/drive;
    float early=(echoTap(37)*.45f+echoTap(71)*.35f+echoTap(103)*.20f);
    room[rp]=y;y=y*(1-p.room)+early*p.room;
   }else{room[rp]=0;}
   if(++vp==voice.length)vp=0;if(++rp==room.length)rp=0;
   // fade in after a preset change, never blend the dry voice into horror presets
   transition=Math.min(1,transition+.002f);y*=transition;
   history[pos]=y;if(targetDelay==0)wetDelay=0;else wetDelay+=(targetDelay-wetDelay)*.002f;
   if(Math.abs(targetDelay-wetDelay)<.01)wetDelay=targetDelay;
   y=read(history,pos,wetDelay);if(++pos==history.length)pos=0;
   smoothGain+=(target-smoothGain)*.005f;
   y*=smoothGain;
   // Preserve headroom for the downstream feedback limiter; soft knee for boosted peaks.
   float a=Math.abs(y);if(a>.55f)y=Math.copySign(.55f+.25f*(float)Math.tanh((a-.55f)/.25f),y);
   y=Math.max(-.8f,Math.min(.8f,y));samples[i]=(short)(y*32767);
  }
 }
}
