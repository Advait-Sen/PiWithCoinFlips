import java.util.Random;
import java.util.function.BiConsumer;

public class PiWithCoinFlips {
    /**
     * {@code 10000} is the best value for this parameter. It results in 99.2% of runs terminating
     * (and 0.8% of runs being too long to be worth finishing)
     */
    public static final int MAX_RUN_LENGTH = 10000;
    public static final int RUN_COUNT = 100000000;

    public static final boolean MULTITHREADED = true;
    /**
     * {@code 1000} threads might be faster, but it causes my pc to hang.
     * It's worth trying to find a middle point between 100 and 1000 that works better, at some point
     */
    public static final int THREAD_COUNT = 100;


    public static void main(String[] args) {
        try {
            multiThread();
        } catch (InterruptedException e) {
            throw new RuntimeException(e);
        }

        if (!MULTITHREADED) {
            singleThread();
        }
    }

    static void singleThread() {
        Random random = new Random();

        double ratioSum = 0;
        double usableRuns = 0;

        long startTime = System.nanoTime();

        for (int i = 0; i < RUN_COUNT; i++) {
            var coinFlip = new CoinFlipRun(random);

            coinFlip.run();

            if (coinFlip.usable()) {
                usableRuns++;
                ratioSum += coinFlip.getRatio();
            }
        }

        long endTime = System.nanoTime();

        double timeTaken = ((double) (endTime - startTime)) / 1e6;

        double averageRatio = ratioSum / usableRuns;
        System.out.println("Single thread:");
        System.out.println("piValue = " + (averageRatio * 4));
        System.out.println("timeTaken = " + timeTaken + "ms");
        System.out.println("Usable runs: " + (usableRuns / RUN_COUNT * 100) + "% of " + RUN_COUNT);
    }

    static void multiThread() throws InterruptedException {

        int batchSize = RUN_COUNT / THREAD_COUNT;

        Data data = new Data();

        BiConsumer<Double, Integer> updater = (rs, r) -> {
            //This doesn't lead to livelock, since the data is computed in parallel, before calling this method
            synchronized (data) {
                data.runs += r;
                data.ratioSum += rs;
            }
        };

        long startTime = System.nanoTime();

        CoinFlipBatch[] batches = new CoinFlipBatch[THREAD_COUNT];

        for (int i = 0; i < THREAD_COUNT; i++) {
            var batch = new CoinFlipBatch(batchSize, updater);
            batches[i] = batch;

            batch.start();
        }

        for (CoinFlipBatch batch : batches) {
            batch.join();
        }

        long endTime = System.nanoTime();

        double timeTaken = ((double) (endTime - startTime)) / 1e9;

        double averageRatio = data.ratioSum / data.runs;

        System.out.println("Multithreaded (" + THREAD_COUNT + " threads):");
        System.out.println("piValue = " + (averageRatio * 4));
        System.out.println("timeTaken = " + timeTaken + "s");
        System.out.println("Usable runs: " + ((double) data.runs / RUN_COUNT * 100) + "% of " + RUN_COUNT);
    }
}

class CoinFlipBatch extends Thread {
    private final int batchRuns;
    private final Random random = new Random();
    private final BiConsumer<Double, Integer> ratioInput;


    CoinFlipBatch(int batchRuns, BiConsumer<Double, Integer> ratioInput) {
        this.batchRuns = batchRuns;
        this.ratioInput = ratioInput;
    }

    @Override
    public void run() {
        int runs = 0;
        double ratioSum = 0;

        for (int i = 0; i < batchRuns; i++) {
            var coinFlip = new CoinFlipRun(random);

            coinFlip.run();

            if (coinFlip.usable()) {
                runs++;
                ratioSum += coinFlip.getRatio();
            }
        }
        ratioInput.accept(ratioSum, runs);
    }
}

class CoinFlipRun implements Runnable {
    private final Random random;

    private int headCount = 0, flipCount = 0;
    private boolean usable = false;

    public CoinFlipRun(Random random) {
        this.random = random;
    }

    @Override
    public void run() {
        int run = 0;
        int length;

        for (length = 0; length < PiWithCoinFlips.MAX_RUN_LENGTH && run <= 0; length++) {
            if (random.nextBoolean()) {
                run++;
            } else {
                run--;
            }
        }

        //This means the run terminated
        if (length < PiWithCoinFlips.MAX_RUN_LENGTH) {
            flipCount = length;

            headCount = (length >> 1) + 1;

            usable = true;
        }
    }

    public double getRatio() {
        return (double) headCount / flipCount;
    }

    public boolean usable() {
        return usable;
    }
}

/**
 * This class is the epitome of how to make something thread-unsafe, but because I'm handling it carefully it works.
 * <p>
 * It was created so that its data could be modified by multiple threads calling lambdas and such.
 * <p>
 * The correct thing to do would be to use synchronised getters and setters on private methods
 * <p>
 * But it's simpler to just use a lock on the object when it's used.
 */
class Data {
    public int runs = 0;
    public double ratioSum = 0;
}
