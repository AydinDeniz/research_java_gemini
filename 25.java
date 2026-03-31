import java.util.*;
import java.util.concurrent.*;
import java.util.stream.Collectors;

public class GenomicAnalysisSystem {

    public static void main(String[] args) {
        String reference = "ATGCATGCATGCATGC";
        List<String> sequences = Arrays.asList(
            "ATGCATGCATGCATGC",
            "ATGCATGCATGCATGG",
            "ATGCATGCATTCATGC",
            "TTGCATGCATGCATGC"
        );

        ForkJoinPool pool = new ForkJoinPool();
        System.out.println("--- Starting Distributed Genomic Analysis ---");

        // 1. Parallel Sequence Alignment
        System.out.println("\n[1] Performing Parallel Sequence Alignment...");
        List<AlignmentResult> alignments = pool.invoke(new AlignmentTask(sequences, reference));
        alignments.forEach(System.out.println);

        // 2. Parallel Variant Calling
        System.out.println("\n[2] Performing Parallel Variant Calling...");
        List<Variant> variants = pool.invoke(new VariantCallingTask(alignments, reference));
        variants.forEach(System.out.println);

        // 3. Phylogenetic Tree Construction (Distance Matrix)
        System.out.println("\n[3] Constructing Phylogenetic Distance Matrix...");
        double[][] matrix = constructDistanceMatrix(sequences);
        printMatrix(matrix, sequences);
    }

    // --- Data Models ---
    record AlignmentResult(String sequence, int score, String aligned) {
        @Override public String toString() { return "Score: " + score + " | Seq: " + sequence; }
    }

    record Variant(int position, char ref, char alt) {
        @Override public String toString() { return "Variant at " + position + ": " + ref + " -> " + alt; }
    }

    // --- Parallel Sequence Alignment (Simplified Needleman-Wunsch) ---
    static class AlignmentTask extends RecursiveTask<List<AlignmentResult>> {
        private final List<String> seqs;
        private final String ref;

        AlignmentTask(List<String> seqs, String ref) { this.seqs = seqs; this.ref = ref; }

        @Override
        protected List<AlignmentResult> compute() {
            if (seqs.size() <= 1) {
                return seqs.stream().map(s -> align(s, ref)).collect(Collectors.toList());
            }
            int mid = seqs.size() / 2;
            AlignmentTask left = new AlignmentTask(seqs.subList(0, mid), ref);
            AlignmentTask right = new AlignmentTask(seqs.subList(mid, seqs.size()), ref);
            left.fork();
            List<AlignmentResult> rightResult = right.compute();
            List<AlignmentResult> leftResult = left.join();
            leftResult.addAll(rightResult);
            return leftResult;
        }

        private AlignmentResult align(String s, String r) {
            int score = 0;
            for (int i = 0; i < Math.min(s.length(), r.length()); i++) {
                if (s.charAt(i) == r.charAt(i)) score += 2;
                else score -= 1;
            }
            return new AlignmentResult(s, score, s);
        }
    }

    // --- Parallel Variant Calling ---
    static class VariantCallingTask extends RecursiveTask<List<Variant>> {
        private final List<AlignmentResult> results;
        private final String ref;

        VariantCallingTask(List<AlignmentResult> results, String ref) { this.results = results; this.ref = ref; }

        @Override
        protected List<Variant> compute() {
            return results.parallelStream()
                .flatMap(res -> {
                    List<Variant> localVariants = new ArrayList<>();
                    for (int i = 0; i < Math.min(res.sequence().length(), ref.length()); i++) {
                        if (res.sequence().charAt(i) != ref.charAt(i)) {
                            localVariants.add(new Variant(i, ref.charAt(i), res.sequence().charAt(i)));
                        }
                    }
                    return localVariants.stream();
                })
                .distinct()
                .sorted(Comparator.comparingInt(Variant::position))
                .collect(Collectors.toList());
        }
    }

    // --- Phylogenetic Tree Logic (Distance Matrix) ---
    private static double[][] constructDistanceMatrix(List<String> sequences) {
        int n = sequences.size();
        double[][] matrix = new double[n][n];
        IntStream.range(0, n).parallel().forEach(i -> {
            for (int j = i + 1; j < n; j++) {
                double dist = calculateHammingDistance(sequences.get(i), sequences.get(j));
                matrix[i][j] = dist;
                matrix[j][i] = dist;
            }
        });
        return matrix;
    }

    private static double calculateHammingDistance(String s1, String s2) {
        int dist = 0;
        int len = Math.min(s1.length(), s2.length());
        for (int i = 0; i < len; i++) {
            if (s1.charAt(i) != s2.charAt(i)) dist++;
        }
        return (double) dist / len;
    }

    private static void printMatrix(double[][] matrix, List<String> seqs) {
        System.out.print("\t");
        for (int i = 0; i < seqs.size(); i++) System.out.print("Seq" + i + "\t");
        System.out.println();
        for (int i = 0; i < matrix.length; i++) {
            System.out.print("Seq" + i + "\t");
            for (int j = 0; j < matrix[i].length; j++) {
                System.out.printf("%.2f\t", matrix[i][j]);
            }
            System.out.println();
        }
    }
}