import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BiConsumer;

import static java.lang.Double.doubleToLongBits;
import static java.lang.Double.longBitsToDouble;

public class PiWithCoinFlips {
    public static final int MAX_RUN_LENGTH = 100000;
    public static final int RUN_COUNT = 1000000000;

    public static final boolean MULTITHREADED = true;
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

        AtomicInteger runs = new AtomicInteger();
        AtomicLong ratioSumAsLong = new AtomicLong(doubleToLongBits(0.0));

        BiConsumer<Double, Integer> updater = (rs, r) -> {
            runs.addAndGet(r);
            ratioSumAsLong.set(doubleToLongBits(rs + longBitsToDouble(ratioSumAsLong.get())));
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

        double averageRatio = longBitsToDouble(ratioSumAsLong.get()) / runs.get();

        System.out.println("Multithreaded (" + THREAD_COUNT + " threads):");
        System.out.println("piValue = " + (averageRatio * 4));
        System.out.println("timeTaken = " + timeTaken + "s");
        System.out.println("Usable runs: " + ((double) runs.get() / RUN_COUNT * 100) + "% of " + RUN_COUNT);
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

    private int headCount = 0, flipCount = 1;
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