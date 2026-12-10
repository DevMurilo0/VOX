package br.com.vox.audio;
final class Dsp {
 private final int rate;
 private final float[] history, echo;
 private int pos, ep;
 private float prevX,hp,lp,smoothGain;
 private double wetDelay,phase;
 Dsp(int rate){this.rate=rate;history=new float[rate*5+2];echo=new float[rate*3/10];}
 void process(short[] samples,int n,int effect,int delayMs,int gain){
 float target=Math.max(0,Math.min(1,gain/100f));int targetDelay=Math.max(0,Math.min(history.length-2,(int)(rate*(delayMs/1000f))));
 for(int i=0;i<n;i++){
 float x=samples[i]/32768f;hp=.98f*(hp+x-prevX);prevX=x;lp+=.25f*(hp-lp);float y=x;
 if(effect==1)y=(float)Math.tanh(lp*4)*.7f;
 else if(effect==2){phase+=2*Math.PI*47/rate;if(phase>=2*Math.PI)phase-=2*Math.PI;y=(float)Math.tanh((.45*x+.55*x*Math.sin(phase))*2)*.75f;}
 else if(effect==3)y=.75f*x+.35f*echo[ep];
 echo[ep]=Math.max(-1,Math.min(1,x+echo[ep]*.25f));if(++ep==echo.length)ep=0;
 history[pos]=y;wetDelay+=(targetDelay-wetDelay)*.002f;
 if(Math.abs(targetDelay-wetDelay)<.01)wetDelay=targetDelay;
 double read=pos-wetDelay;if(read<0)read+=history.length;int j=(int)read;float frac=(float)(read-j);
 y=history[j]*(1-frac)+history[(j+1)%history.length]*frac;if(++pos==history.length)pos=0;
 smoothGain+=(target-smoothGain)*.005f;y=Math.max(-.8f,Math.min(.8f,y*smoothGain));samples[i]=(short)(y*32767);
 }
 }
}
