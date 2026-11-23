package graphpaths;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.PriorityQueue;
import java.util.Random;

/**
 * Dijkstra, A*, and bidirectional Dijkstra on a random geometric graph.
 *
 * The graph is built from a fixed seed: points in a unit square, each connected
 * to its six nearest neighbours with Euclidean weights. All three searches must
 * return the same distance; the interesting difference is how many nodes each
 * one settles before it is sure.
 */
public final class Paths {
    record Edge(int to, double weight) {}

    static int nodes;
    static int[][] adjacency;
    static double[][] weights;
    static double[] xs;
    static double[] ys;

    public static void main(String[] args) throws IOException {
        int count = 5000;
        int neighbours = 6;
        int queries = 300;
        long seed = 21L;
        Path out = Path.of("results.json");
        for (int index = 0; index < args.length; index++) {
            switch (args[index]) {
                case "--nodes" -> count = Integer.parseInt(args[++index]);
                case "--neighbours" -> neighbours = Integer.parseInt(args[++index]);
                case "--queries" -> queries = Integer.parseInt(args[++index]);
                case "--seed" -> seed = Long.parseLong(args[++index]);
                case "--out" -> out = Path.of(args[++index]);
                default -> throw new IllegalArgumentException("unknown argument " + args[index]);
            }
        }

        build(count, neighbours, seed);
        Random random = new Random(seed + 1);
        StringBuilder json = new StringBuilder();
        json.append("{\"nodes\":").append(nodes).append(",\"edges\":").append(edgeCount())
            .append(",\"queries\":[");

        for (int query = 0; query < queries; query++) {
            int source = random.nextInt(nodes);
            int target = random.nextInt(nodes);
            if (source == target) target = (target + 1) % nodes;

            Result dijkstra = search(source, target, false);
            Result astar = search(source, target, true);
            Result bidirectional = bidirectional(source, target);

            if (query > 0) json.append(',');
            json.append(String.format(Locale.ROOT,
                "{\"source\":%d,\"target\":%d,\"distance\":%.9f,"
                    + "\"astar_distance\":%.9f,\"bidirectional_distance\":%.9f,"
                    + "\"settled\":%d,\"astar_settled\":%d,\"bidirectional_settled\":%d,"
                    + "\"ms\":%.3f,\"astar_ms\":%.3f,\"bidirectional_ms\":%.3f}",
                source, target, dijkstra.distance, astar.distance, bidirectional.distance,
                dijkstra.settled, astar.settled, bidirectional.settled,
                dijkstra.ms, astar.ms, bidirectional.ms));
        }
        json.append("]}\n");
        Files.writeString(out, json.toString(), StandardCharsets.UTF_8);
        writeGraph(out.resolveSibling("graph.json"));

        System.out.println(String.format(Locale.ROOT,
            "graph: %d nodes, %d edges; %d queries written to %s",
            nodes, edgeCount(), queries, out));
    }

    record Result(double distance, int settled, double ms) {}

    static void build(int count, int neighbours, long seed) {
        nodes = count;
        Random random = new Random(seed);
        xs = new double[count];
        ys = new double[count];
        for (int index = 0; index < count; index++) {
            xs[index] = random.nextDouble() * 1000;
            ys[index] = random.nextDouble() * 1000;
        }
        int cell = 50;
        int grid = 1000 / cell + 1;
        List<List<Integer>> buckets = new ArrayList<>();
        for (int index = 0; index < grid * grid; index++) buckets.add(new ArrayList<>());
        for (int index = 0; index < count; index++) {
            int cx = (int) (xs[index] / cell);
            int cy = (int) (ys[index] / cell);
            buckets.get(cy * grid + cx).add(index);
        }

        List<List<Edge>> adjacencyList = new ArrayList<>();
        for (int index = 0; index < count; index++) adjacencyList.add(new ArrayList<>());
        for (int index = 0; index < count; index++) {
            int cx = (int) (xs[index] / cell);
            int cy = (int) (ys[index] / cell);
            List<double[]> candidates = new ArrayList<>();
            for (int ring = 1; ring <= 4 && candidates.size() < neighbours * 3; ring++) {
                for (int dy = -ring; dy <= ring; dy++) {
                    for (int dx = -ring; dx <= ring; dx++) {
                        int nx = cx + dx;
                        int ny = cy + dy;
                        if (nx < 0 || ny < 0 || nx >= grid || ny >= grid) continue;
                        for (int other : buckets.get(ny * grid + nx)) {
                            if (other == index) continue;
                            double distance = Math.hypot(xs[index] - xs[other], ys[index] - ys[other]);
                            candidates.add(new double[]{distance, other});
                        }
                    }
                }
            }
            candidates.sort((a, b) -> Double.compare(a[0], b[0]));
            int limit = Math.min(neighbours, candidates.size());
            for (int position = 0; position < limit; position++) {
                int other = (int) candidates.get(position)[1];
                double weight = candidates.get(position)[0];
                adjacencyList.get(index).add(new Edge(other, weight));
                adjacencyList.get(other).add(new Edge(index, weight));
            }
        }

        adjacency = new int[count][];
        weights = new double[count][];
        for (int index = 0; index < count; index++) {
            List<Edge> edges = adjacencyList.get(index);
            adjacency[index] = new int[edges.size()];
            weights[index] = new double[edges.size()];
            for (int position = 0; position < edges.size(); position++) {
                adjacency[index][position] = edges.get(position).to();
                weights[index][position] = edges.get(position).weight();
            }
        }
    }

    static int edgeCount() {
        int total = 0;
        for (int[] row : adjacency) total += row.length;
        return total / 2;
    }

    static Result search(int source, int target, boolean useHeuristic) {
        long started = System.nanoTime();
        double[] distance = new double[nodes];
        Arrays.fill(distance, Double.POSITIVE_INFINITY);
        boolean[] settled = new boolean[nodes];
        PriorityQueue<double[]> queue = new PriorityQueue<>((a, b) -> Double.compare(a[0], b[0]));
        distance[source] = 0;
        queue.add(new double[]{useHeuristic ? heuristic(source, target) : 0, source, 0});
        int count = 0;
        while (!queue.isEmpty()) {
            double[] entry = queue.poll();
            int node = (int) entry[1];
            double current = entry[2];
            if (settled[node]) continue;
            settled[node] = true;
            count += 1;
            if (node == target) {
                return new Result(current, count, (System.nanoTime() - started) / 1e6);
            }
            for (int position = 0; position < adjacency[node].length; position++) {
                int next = adjacency[node][position];
                if (settled[next]) continue;
                double candidate = current + weights[node][position];
                if (candidate < distance[next]) {
                    distance[next] = candidate;
                    double priority = useHeuristic ? candidate + heuristic(next, target) : candidate;
                    queue.add(new double[]{priority, next, candidate});
                }
            }
        }
        return new Result(distance[target], count, (System.nanoTime() - started) / 1e6);
    }

    static Result bidirectional(int source, int target) {
        long started = System.nanoTime();
        double[] forward = new double[nodes];
        double[] backward = new double[nodes];
        Arrays.fill(forward, Double.POSITIVE_INFINITY);
        Arrays.fill(backward, Double.POSITIVE_INFINITY);
        boolean[] settledForward = new boolean[nodes];
        boolean[] settledBackward = new boolean[nodes];
        PriorityQueue<double[]> queueForward = new PriorityQueue<>((a, b) -> Double.compare(a[0], b[0]));
        PriorityQueue<double[]> queueBackward = new PriorityQueue<>((a, b) -> Double.compare(a[0], b[0]));
        forward[source] = 0;
        backward[target] = 0;
        queueForward.add(new double[]{0, source});
        queueBackward.add(new double[]{0, target});
        double[] best = {Double.POSITIVE_INFINITY};
        int settled = 0;

        while (!queueForward.isEmpty() && !queueBackward.isEmpty()) {
            if (queueForward.peek()[0] + queueBackward.peek()[0] >= best[0]) break;
            // The best meeting point is updated when a node is settled on one
            // side and already has a finite label on the other. Scanning every
            // node after each expansion would be O(n) per pop for no gain.
            if (queueForward.peek()[0] <= queueBackward.peek()[0]) {
                settled += expand(queueForward, forward, settledForward, backward, best);
            } else {
                settled += expand(queueBackward, backward, settledBackward, forward, best);
            }
        }
        return new Result(best[0], settled, (System.nanoTime() - started) / 1e6);
    }

    static int expand(PriorityQueue<double[]> queue, double[] own, boolean[] settled, double[] other, double[] best) {
        if (queue.isEmpty()) return 0;
        double[] entry = queue.poll();
        int node = (int) entry[1];
        if (settled[node]) return 0;
        settled[node] = true;
        if (other[node] < Double.POSITIVE_INFINITY) {
            best[0] = Math.min(best[0], own[node] + other[node]);
        }
        for (int position = 0; position < adjacency[node].length; position++) {
            int next = adjacency[node][position];
            if (settled[next]) continue;
            double candidate = own[node] + weights[node][position];
            if (candidate < own[next]) {
                own[next] = candidate;
                queue.add(new double[]{candidate, next});
            }
        }
        return 1;
    }

    static double heuristic(int node, int target) {
        return Math.hypot(xs[node] - xs[target], ys[node] - ys[target]);
    }

    static void writeGraph(Path path) throws IOException {
        StringBuilder json = new StringBuilder();
        json.append("{\"nodes\":[");
        for (int index = 0; index < nodes; index++) {
            if (index > 0) json.append(',');
            json.append(String.format(Locale.ROOT, "[%.4f,%.4f]", xs[index], ys[index]));
        }
        json.append("],\"edges\":[");
        boolean first = true;
        for (int node = 0; node < nodes; node++) {
            for (int position = 0; position < adjacency[node].length; position++) {
                int next = adjacency[node][position];
                if (next < node) continue;
                if (!first) json.append(',');
                first = false;
                json.append(String.format(Locale.ROOT, "[%d,%d,%.9f]", node, next, weights[node][position]));
            }
        }
        json.append("]}\n");
        Files.writeString(path, json.toString(), StandardCharsets.UTF_8);
    }
}
