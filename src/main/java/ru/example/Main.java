package ru.example;

import lombok.NonNull;
import org.jetbrains.annotations.Nullable;

import java.io.PrintStream;
import java.math.BigInteger;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class Main {
    private final static BigInteger THREE = new BigInteger("3");
    private final static BigInteger HUNDRED_THOUSANDS = new BigInteger("100000");
    static void main() throws InterruptedException {
        System.out.println("Choose, what you want to do:\n1 -- standard: find prime numbers\n2 -- find prime factors of a number\n3 -- find prime common divisors");

        Scanner scn = new Scanner(System.in);

        switch (scn.nextLine()) {
            case "1": break;
            case "2": findFactors(scn, null); return;
            case "3": findCommonDivisors(scn, null); return;
            default: System.out.println("Invalid input"); main(); break;
        }

        System.out.println("Enter start and end of searching separated by spaces.");

        String input = scn.nextLine();

        BigInteger start;
        BigInteger end;

        try {
            start = new BigInteger(input.split(" ")[0]);
            end = new BigInteger(input.split(" ")[1]);
        } catch (NullPointerException | ArrayIndexOutOfBoundsException ignored) { System.out.println("Invalid input"); main(); return; }

        if (start.compareTo(end) > 0) throw new IllegalArgumentException("start cannot be > end");
        if (start.compareTo(BigInteger.ZERO) < 0) throw new IllegalArgumentException("start or end cannot be < 0");
        if (start.mod(BigInteger.TWO).equals(BigInteger.ZERO)) start = start.add(BigInteger.ONE);

        if (start.compareTo(new BigInteger(String.valueOf(Long.MAX_VALUE))) < 0 && end.compareTo(new BigInteger(String.valueOf(Long.MAX_VALUE))) < 0) {
            System.out.println("Using Long mode");
            System.out.println("Starting!");
            long startMs = System.currentTimeMillis();

            var outputs = start(Long.parseLong(String.valueOf(start)), Long.parseLong(String.valueOf(end)));

            if (Long.parseLong(String.valueOf(start)) <= 2 && Long.parseLong(String.valueOf(end)) >= 2)
                System.out.println("2");

            Iterator<CompletableFuture<List<Long>>> it = outputs.iterator();
            while (it.hasNext()) {
                CompletableFuture<List<Long>> output = it.next();
                for (Long i : output.join()) {
                    System.out.println(i);
                }
                it.remove();
            }

            System.out.println("The search took " + (System.currentTimeMillis() - startMs) + " ms");
        }

        else {
            System.out.println("Using BigInteger mode");
            System.out.println("Starting!");
            long startMs = System.currentTimeMillis();

            var outputs = start(start, end);

            if (start.compareTo(BigInteger.TWO) <= 0 && end.compareTo(BigInteger.TWO) >= 0)
                System.out.println("2");

            for (CompletableFuture<List<BigInteger>> output : outputs) {
                for (BigInteger i : output.join()) {
                    System.out.println(i);
                }
            }

            System.out.println("The search took " + (System.currentTimeMillis() - startMs) + " ms");
        }
    }


    public static void findCommonDivisors(@Nullable Scanner scn, @Nullable PrintStream out) {
        if (scn == null) scn = new Scanner(System.in);
        if (out == null) out = System.out;

        out.println("Enter numbers separated by spaces.");

        final List<Long> numbers = new ArrayList<>();

        while (numbers.isEmpty()) {
            try {
                Arrays.stream(scn.nextLine().split(" "))
                        .map(Long::parseLong)
                        .forEach(numbers::add);

                if (numbers.isEmpty()) throw new NumberFormatException();
            } catch (NumberFormatException | NullPointerException ignored) {
                out.println("Invalid input");
            }
        }

        final List<List<Long>> primes = new ArrayList<>();

        for (final long number : numbers) {
            if (number < 1) {
                out.println("Only positive numbers are supported.");
                return;
            }

            final var futures = start(3, number);
            final List<Long> divisors = new ArrayList<>();

            long temp = number;
            if (temp >= 2) {
                while (temp % 2 == 0) {
                    divisors.add(2L);
                    temp /= 2;
                }
            }

            CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();

            for (CompletableFuture<List<Long>> future : futures) {
                divisors.addAll(future.join());
            }

            divisors.removeIf(prime -> number % prime != 0);

            primes.add(divisors);
        }

        final List<Long> candidates = new ArrayList<>(primes.getFirst());

        primes.stream().skip(1).forEach(candidates::retainAll);

        if (candidates.isEmpty()) {
            System.out.println("Numbers are coprime");
            return;
        }

        out.println("Result: " + candidates.stream().sorted().map(String::valueOf).collect(Collectors.joining(", ")));
    }


    public static void findFactors(@Nullable Scanner scn, @Nullable PrintStream out) throws InterruptedException {
        if (scn == null) scn = new Scanner(System.in);
        if (out == null) out = System.out;
        out.println("Enter a number");
        AtomicLong number = new AtomicLong(Long.parseLong(scn.nextLine()));
        if (number.longValue() < 2) {
            out.println("Invalid input");
            main();
        } else {
            final List<Long> primes = Stream.concat(start(1L, (long) Math.ceil(Math.sqrt(number.doubleValue()))).stream().map(CompletableFuture::join).flatMap(Collection::stream), Stream.of(1L, 2L)).toList();

            var result = Collections.synchronizedList(new ArrayList<Long>());

            out.println("Starting!");

            long startMs = System.currentTimeMillis();

            Set<CompletableFuture<Void>> futures = new HashSet<>();

            for (long prime : primes) {
                futures.add(CompletableFuture.runAsync(() -> {
                    long current;
                    while ((current = number.get()) % prime == 0 && prime != 1) {
                        if (number.compareAndSet(current, current / prime)) {
                            result.add(prime);
                        }
                    }
                }));
            }

            for (CompletableFuture<Void> future : futures) {
                future.join();
            }


            out.println("Result:");
            if (!(number.get() == new AtomicLong(1).get())) out.print(number + " ");
            for (Long prime : result) {
                out.print(prime + " ");
            }
            out.print("\nThe search took " + (System.currentTimeMillis() - startMs) + " ms");
        }
    }

    private static void work(@NonNull List<CompletableFuture<List<BigInteger>>> outputs, final BigInteger start, final BigInteger end) {
        outputs.add(CompletableFuture.supplyAsync(() -> {
            List<BigInteger> output = new ArrayList<>();
            for (BigInteger i = start; i.compareTo(end) < 1; i = i.add(BigInteger.TWO)) {
                boolean ok = !i.equals(BigInteger.ONE);
                for (BigInteger j = THREE; j.multiply(j).compareTo(i) < 1; j = j.add(BigInteger.TWO)) {
                    if (i.mod(j).equals(BigInteger.ZERO) && !i.equals(j)) {
                        ok = false;
                        break;
                    }
                }
                if (ok){
                    output.add(i);
                }
            }
            return output;
        }));
    }

    public static @NonNull List<CompletableFuture<List<BigInteger>>> start(final BigInteger start, final BigInteger end) {
        List<CompletableFuture<List<BigInteger>>> outputs = new ArrayList<>();
        BigInteger max = start;
        while (true) {
            if (max.add(HUNDRED_THOUSANDS).compareTo(end) < 0) {
                work(outputs, max, max.add(HUNDRED_THOUSANDS));
                max = max.add(HUNDRED_THOUSANDS);
            } else {
                work(outputs, max, end);
                break;
            }
        }

        return outputs;
    }

    private static void work(@NonNull List<CompletableFuture<List<Long>>> outputs, final long start, final long end) {
        outputs.add(CompletableFuture.supplyAsync(() -> {
            List<Long> output = new ArrayList<>();
            for (long i = start; i <= end; i+=2){
                boolean ok = i != 1;
                for (long j = 3; j * j <= i; j+=2) {
                    if (i%j == 0 && i != j) {
                        ok = false;
                        break;
                    }
                }
                if (ok){
                    output.add(i);
                }
            }
            return output;
        }));
    }

    public static @NonNull List<CompletableFuture<List<Long>>> start(long start, long end) {
        List<CompletableFuture<List<Long>>> outputs = new ArrayList<>();
        long max = start;
        while (true) {
            if (max + 1000 < end) {
                work(outputs, max, max + 1000);
                max += 1000;
            } else {
                work(outputs, max, end);
                break;
            }
        }

        return outputs;
    }
}
