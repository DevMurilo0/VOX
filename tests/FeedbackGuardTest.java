package br.com.vox.audio;
public final class FeedbackGuardTest {
 public static void main(String[] args){
  FeedbackGuard g=new FeedbackGuard(48000);short[] b=new short[480];
  for(int k=0;k<100;k++){for(int i=0;i<b.length;i++)b[i]=(short)(14000*Math.sin(2*Math.PI*1500*(k*480+i)/48000));g.input(b,b.length,true,false,-42);g.output(b,b.length,true);for(short x:b)if(Math.abs((int)x)>10485)throw new AssertionError("limiter");}
  if(!g.tripped()||Math.abs(g.frequency()-1500)>50)throw new AssertionError("sustained tone not detected");
  FeedbackGuard q=new FeedbackGuard(48000);java.util.Random r=new java.util.Random(8);
  for(int k=0;k<120;k++){for(int i=0;i<b.length;i++)b[i]=(short)(r.nextInt(5000)-2500);q.input(b,b.length,true,true,-42);q.output(b,b.length,true);}
  if(q.tripped())throw new AssertionError("noise false trip");
  FeedbackGuard s=new FeedbackGuard(48000);for(int k=0;k<60;k++){java.util.Arrays.fill(b,(short)50);s.input(b,b.length,false,true,-42);s.output(b,b.length,false);}
  if(Math.abs(b[479])>5)throw new AssertionError("gate");
  System.out.println("PASS: feedback tone, noise, gate, limiter");
 }
}
