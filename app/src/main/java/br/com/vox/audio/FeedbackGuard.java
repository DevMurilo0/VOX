package br.com.vox.audio;

/** Experimental acoustic-feedback guard. No allocations on the audio path. */
final class FeedbackGuard {
 private static final int N=2048, HOP=1024;
 private final int rate;
 private final float[] ring=new float[N], window=new float[N], re=new float[N], im=new float[N];
 private final Notch[] notches={new Notch(),new Notch(),new Notch()};
 private int pos,filled,hop,previousBin=-100,stable,afterNotch,hot;
 private float lastX,hp,lp,gate=0,duck=1,limiter=1;
 private int hold;
 private boolean tripped;
 private float toneHz;
 FeedbackGuard(int rate){this.rate=rate;for(int i=0;i<N;i++)window[i]=(float)(.5-.5*Math.cos(2*Math.PI*i/(N-1)));}
 boolean tripped(){return tripped;}
 float frequency(){return toneHz;}
 float attenuation(){return duck;}
 void input(short[] data,int n,boolean anti,boolean useGate,int thresholdDb){
  double power=0;int peak=0;
  for(int i=0;i<n;i++){
   int raw=data[i];peak=Math.max(peak,Math.abs(raw));float x=raw/32768f;power+=x*x;
   // Analyze the original capture, not the intentionally distorted voice.
   if(anti){ring[pos]=x;pos=(pos+1)&(N-1);if(filled<N)filled++;if(++hop>=HOP){hop=0;if(filled==N)analyze();}}
  }
  if(!anti){stable=afterNotch=hot=0;previousBin=-100;toneHz=0;for(Notch f:notches)f.clear();filled=hop=pos=0;}
  if(anti){if(peak>=32000&&power/n>.10)hot+=n;else hot=Math.max(0,hot-n);if(hot>=rate*12/100)tripped=true;}
  float rms=(float)Math.sqrt(power/Math.max(1,n));float threshold=(float)Math.pow(10,thresholdDb/20.0);
  if(!useGate||rms>=threshold)hold=rate/5;else hold=Math.max(0,hold-n);
  float gateTarget=(!useGate||hold>0)?1:0.025f;
  for(int i=0;i<n;i++){
   float x=data[i]/32768f;
   // 90 Hz high pass and gentle 7.5 kHz low pass, only with protection.
   if(anti){hp=.9883f*(hp+x-lastX);lastX=x;lp+=.625f*(hp-lp);x=lp;for(Notch f:notches)x=f.apply(x);}
   gate+=(gateTarget-gate)*(gateTarget>gate?.009f:.0008f);
   data[i]=(short)(Math.max(-1,Math.min(.9999f,x*gate))*32767);
  }
 }
 void output(short[] data,int n,boolean anti){
  float target=anti?(stable>=4?.28f:toneHz>0?.65f:1):1;
  for(int i=0;i<n;i++){
   duck+=(target-duck)*(target<duck?.005f:.0001f);
   float y=data[i]/32768f*duck;
   // Peak limiter never boosts quiet material; a conservative ceiling in protected mode.
   float ceiling=anti?.32f:.70f;
   float needed=Math.min(1,ceiling/Math.max(.00001f,Math.abs(y)));
   limiter=needed<limiter?needed:Math.min(1,limiter+.00005f);
   y*=limiter;if(tripped)y=0;
   data[i]=(short)(Math.max(-ceiling,Math.min(ceiling,y))*32767);
  }
 }
 private void analyze(){
  for(int i=0;i<N;i++){re[i]=ring[(pos+i)&(N-1)]*window[i];im[i]=0;}
  for(int i=1,j=0;i<N;i++){int bit=N>>1;for(; (j&bit)!=0;bit>>=1)j^=bit;j^=bit;if(i<j){float z=re[i];re[i]=re[j];re[j]=z;}}
  for(int len=2;len<=N;len<<=1){double angle=-2*Math.PI/len;float wr0=(float)Math.cos(angle),wi0=(float)Math.sin(angle);
   for(int i=0;i<N;i+=len){float wr=1,wi=0;for(int j=0;j<len/2;j++){int a=i+j,b=a+len/2;float vr=re[b]*wr-im[b]*wi,vi=re[b]*wi+im[b]*wr;re[b]=re[a]-vr;im[b]=im[a]-vi;re[a]+=vr;im[a]+=vi;float w=wr*wr0-wi*wi0;wi=wr*wi0+wi*wr0;wr=w;}}
  }
  int lo=Math.max(3,180*N/rate),hi=Math.min(N/2-3,9000*N/rate),best=lo;
  double total=0,peak=0;for(int i=1;i<N/2;i++){double p=power(i);total+=p;if(i>=lo&&i<=hi&&p>peak){peak=p;best=i;}}
  double band=power(best-1)+peak+power(best+1);
  double rms=Math.sqrt(total)*2/N;
  boolean narrow=band>total*.76 && rms>.018 && peak>12*(power(best-3)+power(best+3)+1e-8);
  if(narrow){stable=Math.abs(best-previousBin)<=1?stable+1:1;previousBin=best;}
  else{stable=Math.max(0,stable-2);afterNotch=Math.max(0,afterNotch-2);return;}
  if(stable>=4){
   float hz=(float)best*rate/N;
   toneHz=hz;boolean known=false;
   for(Notch f:notches)if(f.hz>0&&Math.abs(f.hz-hz)<Math.max(45,hz*.035f))known=true;
   if(!known){for(Notch f:notches)if(f.hz==0){f.configure(hz,rate);known=true;break;}}
   if(stable>=7&&rms>.035)afterNotch++;else afterNotch=Math.max(0,afterNotch-1);
   if(afterNotch>=16)tripped=true;
  }
 }
 private double power(int i){return (double)re[i]*re[i]+(double)im[i]*im[i];}
 private static final class Notch{
  float hz,b0,b1,b2,a1,a2,z1,z2;
  void clear(){hz=z1=z2=0;}
  void configure(float f,int rate){hz=f;double w=2*Math.PI*f/rate,alpha=Math.sin(w)/(2*18),a=1+alpha;b0=b2=(float)(1/a);b1=a1=(float)(-2*Math.cos(w)/a);a2=(float)((1-alpha)/a);z1=z2=0;}
  float apply(float x){if(hz==0)return x;float y=b0*x+z1;z1=b1*x-a1*y+z2;z2=b2*x-a2*y;return y;}
 }
}
