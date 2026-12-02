// Original prototype: radix-2 Cooley-Tukey FFT, single class, as written in
// the project report "FFT implementation in Java". Transcribed from the
// printed listing; only line breaks introduced by the PDF were joined. 
// Kept unchanged as the baseline of the prototype review
// (docs/prototype-review.md). Not part of the product build.
package fftcta;

public class FFTcta {

    private final int MAX_POINTS = 1024, MAX_PTS2 = 512;
    //sample data
    private double xx[] = new double[MAX_POINTS];
    private final double T_s = 1.0 / 8.0e3;
    private final double f1 = 1.0e3, f2 = 2.0e3;
    private double si_re[] = new double[MAX_POINTS];
    private double si_im[] = new double[MAX_POINTS];
    private double so_re[] = new double[MAX_POINTS];
    private double so_im[] = new double[MAX_POINTS];
    private int N_SAMPLES = 0;
    int NN, NN2, Nlog2;
    int stage;
    private double WNn_re[] = new double[MAX_PTS2];
    private double WNn_im[] = new double[MAX_PTS2];

    private void TestData()
    {
        int k;

        N_SAMPLES = 8;

        for (k = 0; k < N_SAMPLES; k++)
        {
            xx[k] = Math.sin(2.0*Math.PI*f1*T_s*k) + 0.5 * Math.sin(2.0*Math.PI*f2*T_s*k + Math.PI*0.75);
        }
    }

    private void ShowTestData()
    {
        int k;

        System.out.println("   k      data ");
        System.out.println("------------------");
        for (k = 0; k < N_SAMPLES; k++)
        {
            System.out.printf("%4d %10.4f\n", k, xx[k]);
        }
        System.out.println("------------------\n");
    }

    private int BitRev(int k)
    {
        int i = 0, k_br = 0;
        for (;;)
        {
            k_br |= k & 1;
            k >>= 1;
            i++;
            if (i >= Nlog2)
                break;
            k_br <<= 1;
        }
        return k_br;
    }

    private void Computetwiddlefact(double num_of_samples)
    {
        int k;
        //compute Wn factors...
        System.out.println("Wn factors..");
        System.out.println("    n    Re{WNn}    In{WNn} ");
        System.out.println("---------------------------");
        for (k = 0; k < num_of_samples; k++)
        {
            WNn_re[k] = Math.cos(2.0*Math.PI*k/num_of_samples);
            WNn_im[k] = -Math.sin(2.0*Math.PI*k/num_of_samples);
            System.out.printf("%4d %10.4f %10.4f\n", k, WNn_re[k], WNn_im[k]);
        }
        System.out.println("---------------------------");
    }
    private boolean FfftInit()
    {
        int k;

        NN = N_SAMPLES;
        NN2 = NN / 2;
        Nlog2 = 0;
        k = NN;
        while (k != 1)
        {
            if (k % 2 == 1)
                return false;
            k /= 2;
            Nlog2++;
        }
        System.out.printf("Number of Stages: %d\n\n", Nlog2);

        //Computetwiddlefact(NN);
        System.out.println("---------------------------\n");
        // store time domain samples in bit reversed order

        for (k = 0; k < NN; k++)
        {
            so_re[BitRev(k)] = xx[k];
            //System.out.printf("%2f\n", xx[k]);
            so_im[k] = 0.0;
        }

        return true;
    }

    private void FftStage(int stage)
    {
        int k,j,p1 = 0,p2 = 0;

        for (k = 0; k < NN; k++)
        {
            si_re[k] = so_re[k];
            //System.out.printf("s0: %2f,%2f,%2d,,%2d\n",so_re[BitRev(k)],si_re[k],k,BitRev(k));
            si_im[k] = so_im[k];
        }

        //perform fft stage computation
        if (stage == 0)
        {
            for (k = 0; k < NN; k = k + 2)
            {
                p1 = k;
                p2 = k + 1;
                System.out.printf("p1:%2d, p2:%2d\n",p1,p2);

                so_re[p1] = si_re[p1] + si_re[p2];
                //System.out.printf("%2f,%2f\n",si_re[k],si_re[k + 1]);
                so_re[p2] = si_re[p1] - si_re[p2];
                so_im[p1] = si_im[p1] + si_im[p2];
                so_im[p2] = si_im[p1] - si_im[p2];
            }
        }
        else
        {
            p2 = 0;
            Computetwiddlefact(Math.pow(2,stage+1));

            for (k = 0; k < NN; k = p2 + 1)
            {
                for (j = 0; j < Math.pow(2,stage); j++)
                {
                    p1 = k + j;
                    p2 = p1 + (int)Math.pow(2,stage);

                    //p3 = p1 - k;
                    //p4 = p3 + (int)Math.pow(2,stage);

                    System.out.printf("p1:%2d, p2:%2d\n",p1,p2);
                    //System.out.printf("p3:%2d, p4:%2d\n",p3,p4);
                    so_re[p1] = si_re[p1] + (WNn_re[j] * si_re[p2] - WNn_im[j] * si_im[p2]);
                    so_im[p1] = si_im[p1] + (WNn_im[j] * si_re[p2] + WNn_re[j] * si_im[p2]);

                    so_re[p2] = si_re[p1] -(WNn_re[j] * si_re[p2] - WNn_im[j] * si_im[p2]);
                    so_im[p2] = si_im[p1] - (WNn_im[j] * si_re[p2] + WNn_re[j] * si_im[p2]);
                }
            }

        }

        //display result of stage computation
        System.out.println("---------------------------------------");
        System.out.printf("------------ stage %2d -----------------\n", stage);
        System.out.println("---------------------------------------");
        System.out.println(" k    Re{si}     Im{si}     Re{so}     Im{so}");
        System.out.println("---------------------------------------");
        for (k = 0; k < NN; k++)
        {
            System.out.printf("%2d %10.5f %10.5f %10.5f %10.5f\n",k,si_re[k],si_im[k],so_re[k],so_im[k]);
        }
        System.out.println("---------------------------------------");
    }

    public FFTcta()
    {
        System.out.println("--- FFTcta Cooley-Tukey FFT Algorithm ---\n");
    }

    public static void main(String[] args) {
        // TODO Auto-generated method stub

        FFTcta FftObj = new FFTcta();
        FftObj.TestData();
        FftObj.ShowTestData();
        if (!FftObj.FfftInit())
        {
            System.out.printf("*** %d is not a power of 2. Good-Bye\n", FftObj.NN);
            System.exit(1);
        }

        for (FftObj.stage = 0; FftObj.stage < FftObj.Nlog2; FftObj.stage++)
        {
            FftObj.FftStage(FftObj.stage);
        }

        System.out.println("\nThankyou for using FFTcta!!");
    }

}
