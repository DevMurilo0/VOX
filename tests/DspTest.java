package br.com.vox.audio;
public class DspTest {
 public static void main(String[] a){
 for(int fx=0;fx<4;fx++){
 Dsp d=new Dsp(48000);short[] b=new short[480];long sum=0;
 for(int k=0;k<100;k++){for(int i=0;i<b.length;i++)b[i]=(short)(22000*Math.sin((k*480+i)*2*Math.PI*250/48000));d.process(b,b.length,fx,0,100);for(short x:b){if(Math.abs((int)x)>26214)throw new AssertionError("clip");sum+=Math.abs((int)x);}}
 if(sum==0)throw new AssertionError("silence");
 }
 Dsp d=new Dsp(48000);short[] b=new short[480];for(int k=0;k<600;k++)d.process(b,b.length,0,5000,100);
 b[0]=30000;d.process(b,b.length,0,5000,100);for(short x:b)if(x!=0)throw new AssertionError("early audio");
 int hit=-1;for(int k=1;k<=501;k++){java.util.Arrays.fill(b,(short)0);d.process(b,b.length,0,5000,100);for(int i=0;i<b.length;i++)if(b[i]!=0&&hit<0)hit=k*480+i;}
 if(Math.abs(hit-240000)>2)throw new AssertionError("delay: "+hit);
 System.out.println("PASS: 4 efeitos e atraso de 5 s");
 }
}
