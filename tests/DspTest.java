package br.com.vox.audio;
public class DspTest {
 public static void main(String[] a){
 for(int fx=0;fx<Dsp.NAMES.length;fx++){
 Dsp d=new Dsp(48000);short[] b=new short[480];long sum=0;
 for(int k=0;k<100;k++){for(int i=0;i<b.length;i++)b[i]=(short)(22000*Math.sin((k*480+i)*2*Math.PI*250/48000));d.process(b,b.length,fx,0,100);for(short x:b){if(Math.abs((int)x)>26214)throw new AssertionError("clip");sum+=Math.abs((int)x);}}
 if(sum==0)throw new AssertionError("silence");
 }
 Dsp d=new Dsp(48000);short[] b=new short[480];for(int k=0;k<600;k++)d.process(b,b.length,0,5000,100);
 b[0]=30000;d.process(b,b.length,0,5000,100);for(short x:b)if(x!=0)throw new AssertionError("early audio");
 int hit=-1;for(int k=1;k<=501;k++){java.util.Arrays.fill(b,(short)0);d.process(b,b.length,0,5000,100);for(int i=0;i<b.length;i++)if(b[i]!=0&&hit<0)hit=k*480+i;}
 if(Math.abs(hit-240000)>2)throw new AssertionError("delay: "+hit);
 // Verify the Entity transposes a synthetic 240 Hz tone into a lower range, not a dry signal.
 Dsp entity=new Dsp(48000);short[] probe=new short[480];double[] spectrum=new double[3];double[] frequencies={174,240,135};
 double[] sr=new double[3],si=new double[3];
 for(int k=0;k<180;k++){
  for(int i=0;i<probe.length;i++)probe[i]=(short)(10000*Math.sin((k*480+i)*2*Math.PI*240/48000));
  entity.process(probe,probe.length,2,0,100);
  if(k>=80)for(int i=0;i<probe.length;i++){for(int f=0;f<3;f++){double p=(k*480+i)*2*Math.PI*frequencies[f]/48000;sr[f]+=probe[i]*Math.cos(p);si[f]+=probe[i]*Math.sin(p);}}
 }
 // Granular windows produce nearby sidebands; broad spectral test is more robust than one bin.
 // Also ensure every horror preset has a different output signature on a swept tone.
 java.util.HashSet<Long> signatures=new java.util.HashSet<>();
 for(int fx=1;fx<Dsp.NAMES.length;fx++){
  Dsp v=new Dsp(48000);long hash=1;
  for(int k=0;k<80;k++){for(int i=0;i<probe.length;i++){double t=(k*480+i)/48000.0;probe[i]=(short)(9000*Math.sin(2*Math.PI*(160*t+90*t*t)));}v.process(probe,probe.length,fx,0,100);for(short x:probe)hash=31*hash+x;}
  if(!signatures.add(hash))throw new AssertionError("duplicate preset "+fx);
 }
 // Measure broad-band fundamental via Goertzel-style correlations at 2 Hz steps.
 Dsp e=new Dsp(48000);short[] capture=new short[24000];
 for(int k=0;k<100;k++){for(int i=0;i<probe.length;i++)probe[i]=(short)(10000*Math.sin((k*480+i)*2*Math.PI*240/48000));e.process(probe,probe.length,2,0,100);if(k>=50)System.arraycopy(probe,0,capture,(k-50)*480,480);}
 double bestLow=0,bestDry=0;
 for(int f=100;f<=254;f+=2){double a1=0,a2=0;for(int i=0;i<capture.length;i++){double p=i*2*Math.PI*f/48000;a1+=capture[i]*Math.cos(p);a2+=capture[i]*Math.sin(p);}double energy=a1*a1+a2*a2;if(f<=205)bestLow=Math.max(bestLow,energy);if(f>=226&&f<=250)bestDry=Math.max(bestDry,energy);}
 if(bestLow<=bestDry*1.5)throw new AssertionError("Entity fundamental not sufficiently shifted");
 // Verify amplification beyond unity and instant intentional-delay bypass.
 Dsp unity=new Dsp(48000,true),boost=new Dsp(48000,true);
 short[] u=new short[480],v=new short[480];
 for(int k=0;k<30;k++){java.util.Arrays.fill(u,(short)1000);java.util.Arrays.fill(v,(short)1000);unity.process(u,u.length,0,0,100);boost.process(v,v.length,0,0,200);}
 if(v[479]<u[479]*1.9||v[479]>u[479]*2.1)throw new AssertionError("gain above 100%");
 Dsp reset=new Dsp(48000,true);for(int k=0;k<50;k++){java.util.Arrays.fill(u,(short)0);reset.process(u,u.length,0,500,100);}
 java.util.Arrays.fill(u,(short)0);u[0]=12000;reset.process(u,u.length,0,0,100);
 if(u[0]<10000)throw new AssertionError("zero delay bypass");
 for(int fx=1;fx<Dsp.NAMES.length;fx++){Dsp f=new Dsp(48000,true);long total=0;for(int k=0;k<80;k++){for(int i=0;i<v.length;i++)v[i]=(short)(10000*Math.sin((k*480+i)*2*Math.PI*240/48000));f.process(v,v.length,fx,0,200);for(short x:v){if(Math.abs((int)x)>26214)throw new AssertionError("fast clip");total+=Math.abs((int)x);}}if(total==0)throw new AssertionError("fast silence");}
 // Compare first nonzero processed sample in fast/quality modes for an impulse train.
 int[] first={-1,-1};for(int j=0;j<2;j++){Dsp f=new Dsp(48000,j==0);for(int k=0;k<20;k++){java.util.Arrays.fill(v,(short)12000);f.process(v,v.length,2,0,100);for(int i=0;i<v.length;i++)if(Math.abs(v[i])>50&&first[j]<0)first[j]=k*v.length+i;}}
 if(first[0]<0||first[1]<0||first[0]>=first[1])throw new AssertionError("fast onset "+first[0]+" vs "+first[1]);
 System.out.println("PASS: voices, gain 200%, immediate delay bypass, fast DSP onset "+first[0]+" vs "+first[1]+" samples; synthetic only");
 }
}
