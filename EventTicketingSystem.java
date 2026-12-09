import java.util.*;

/**
 * Simplified Dynamic Event Ticketing & Waitlist Manager (CLI)
 *
 * Meets the project proposal using:
 *  - Self-Balancing AVL Tree (with LL/RR/LR/RL rotations) for confirmed attendees & seat range search
 *  - Standard FIFO Queue (LinkedList) for automatic waitlist promotions
 *  - Head-to-head benchmark comparing AVL Tree vs. Unbalanced BST
 *
 * Run in terminal: java EventTicketingSystem.java
 */
public class EventTicketingSystem {

    // ---- 1. Data Models ----

    record Seat(String code, String tier, double price) implements Comparable<Seat> {
        public int compareTo(Seat o) {
            int c = Double.compare(price, o.price);
            return c != 0 ? c : code.compareTo(o.code);
        }
        public String toString() { return String.format("%s (%s $%.0f)", code, tier, price); }
    }

    static class User implements Comparable<User> {
        final int id, priority; // 1=VIP, 2=Priority, 3=General
        final String name;
        final long seq;
        final double budget;
        Seat seat;

        User(int id, String name, int priority, long seq, double budget, Seat seat) {
            this.id = id; this.name = name; this.priority = priority;
            this.seq = seq; this.budget = budget; this.seat = seat;
        }

        public int compareTo(User o) {
            if (priority != o.priority) return Integer.compare(priority, o.priority);
            return Long.compare(seq, o.seq);
        }

        public String toString() {
            String[] labels = {"", "VIP", "Priority", "General"};
            String s = (seat != null) ? seat.toString() : String.format("WAITLIST (max $%.0f)", budget);
            return String.format("#%d | %-12s | %-8s | %s", id, name, labels[priority], s);
        }
    }

    // ---- 2. Self-Balancing AVL Tree ----

    // Generic AVL Tree: T can be a User or Seat because both implement Comparable<T>.
    // The smaller value is stored in the left subtree and the larger value in the right subtree.
    static class AVLTree<T extends Comparable<T>> {

        // One node represents one value and stores links to its left/right children.
        // The height h starts at 1 because a newly inserted node has one level.
        static class Node<T> {
            T val; Node<T> left, right; int h = 1;
            Node(T v) { val = v; }
        }

        // root points to the top node, size counts stored values, and rotations tracks balancing operations.
        Node<T> root;
        int size;
        long rotations;

        // h() returns 0 for an empty child and otherwise returns the stored node height.
        int h(Node<T> n) { return n == null ? 0 : n.h; }

        // height() returns the height of the complete AVL Tree using the root height.
        int height() { return h(root); }

        // bf() calculates: (left subtree height) - (right subtree height).
        // A valid AVL balance factor must be -1, 0, or 1.
        int bf(Node<T> n) { return n == null ? 0 : h(n.left) - h(n.right); }

        // fix() recalculates a node's height after insertion, deletion, or a rotation.
        void fix(Node<T> n) { n.h = 1 + Math.max(h(n.left), h(n.right)); }

        // Right rotation is used for left-heavy (LL or LR) situations.
        // The left child becomes the new root of this subtree.
        Node<T> rotRight(Node<T> y) {
            Node<T> x = y.left; y.left = x.right; x.right = y;
            fix(y); fix(x); rotations++; return x;
        }

        // Left rotation is used for right-heavy (RR or RL) situations.
        // The right child becomes the new root of this subtree.
        Node<T> rotLeft(Node<T> x) {
            Node<T> y = x.right; x.right = y.left; y.left = x;
            fix(x); fix(y); rotations++; return y;
        }

        // balance() fixes the four AVL cases: LL, RR, LR, and RL.
        // A positive balance factor means left-heavy; a negative factor means right-heavy.
        Node<T> balance(Node<T> n) {
            fix(n);
            int b = bf(n);

            // Left-heavy: perform an extra left rotation for LR, then a right rotation.
            if (b > 1) { if (bf(n.left) < 0) n.left = rotLeft(n.left); return rotRight(n); }

            // Right-heavy: perform an extra right rotation for RL, then a left rotation.
            if (b < -1) { if (bf(n.right) > 0) n.right = rotRight(n.right); return rotLeft(n); }

            // The node is already balanced, so no rotation is needed.
            return n;
        }

        // insert() starts insertion at the root and replaces the root after balancing.
        void insert(T v) { root = ins(root, v); }

        // ins() recursively finds the correct position using compareTo().
        // A new node increments size, and duplicate values are ignored.
        Node<T> ins(Node<T> n, T v) {
            if (n == null) { size++; return new Node<>(v); }
            int c = v.compareTo(n.val);
            if (c < 0) n.left = ins(n.left, v);
            else if (c > 0) n.right = ins(n.right, v);
            else return n; // Duplicate value: do not add a second node.
            return balance(n); // Balance the tree while the recursive calls unwind.
        }

        // delete() starts deletion at the root and replaces it after balancing.
        void delete(T v) { root = del(root, v); }

        // del() finds and removes a value, including nodes with zero, one, or two children.
        Node<T> del(Node<T> n, T v) {
            if (n == null) return null;
            int c = v.compareTo(n.val);

            if (c < 0) n.left = del(n.left, v);
            else if (c > 0) n.right = del(n.right, v);
            else {
                // Nodes with one or no child are replaced directly by their existing child.
                if (n.left == null || n.right == null) { size--; return n.left != null ? n.left : n.right; }

                // Nodes with two children use the smallest value in the right subtree as successor.
                Node<T> s = n.right; while (s.left != null) s = s.left;
                n.val = s.val; n.right = del(n.right, s.val);
            }
            return balance(n); // Restore AVL balance after deletion.
        }

        // contains() searches for a value without using recursion.
        // Lower values move left and higher values move right.
        boolean contains(T v) {
            for (Node<T> c = root; c != null; ) {
                int cmp = v.compareTo(c.val);
                if (cmp == 0) return true;
                c = cmp < 0 ? c.left : c.right;
            }
            return false;
        }

        // inOrder() performs a left-root-right traversal and stores values in ascending order.
        List<T> inOrder() { List<T> out = new ArrayList<>(); walk(root, out); return out; }
        void walk(Node<T> n, List<T> out) {
            if (n == null) return;
            walk(n.left, out); out.add(n.val); walk(n.right, out);
        }

        // rangeSearch() finds values in the inclusive range [lo, hi].
        // The range() method prunes left or right branches that cannot contain matches.
        List<T> rangeSearch(T lo, T hi) { List<T> out = new ArrayList<>(); range(root, lo, hi, out); return out; }
        void range(Node<T> n, T lo, T hi, List<T> out) {
            if (n == null) return;
            if (n.val.compareTo(lo) > 0) range(n.left, lo, hi, out);
            if (n.val.compareTo(lo) >= 0 && n.val.compareTo(hi) <= 0) out.add(n.val);
            if (n.val.compareTo(hi) < 0) range(n.right, lo, hi, out);
        }
    }

    // ---- 3. Unbalanced BST (for Head-to-Head Benchmark) ----

    static class UnbalancedBST<T extends Comparable<T>> {
        static class Node<T> { T val; Node<T> left, right; Node(T v) { val = v; } }
        Node<T> root;

        void insert(T v) {
            if (root == null) { root = new Node<>(v); return; }
            Node<T> c = root;
            while (true) {
                int cmp = v.compareTo(c.val);
                if (cmp < 0) { if (c.left == null) { c.left = new Node<>(v); return; } c = c.left; }
                else if (cmp > 0) { if (c.right == null) { c.right = new Node<>(v); return; } c = c.right; }
                else return;
            }
        }

        boolean contains(T v) {
            for (Node<T> c = root; c != null; ) {
                int cmp = v.compareTo(c.val);
                if (cmp == 0) return true;
                c = cmp < 0 ? c.left : c.right;
            }
            return false;
        }

        int height() {
            if (root == null) return 0;
            Queue<Node<T>> q = new LinkedList<>(); q.add(root);
            int h = 0;
            while (!q.isEmpty()) {
                h++;
                for (int i = q.size(); i > 0; i--) {
                    Node<T> n = q.poll();
                    if (n.left != null) q.add(n.left);
                    if (n.right != null) q.add(n.right);
                }
            }
            return h;
        }
    }

    // ---- 4. Ticketing State & Core Operations ----

    final AVLTree<User> confirmed = new AVLTree<>();
    final AVLTree<Seat> seats = new AVLTree<>();
    final Queue<User> waitlist = new LinkedList<>();
    final Map<Integer, User> byId = new HashMap<>();
    int nextId = 1001;
    long nextSeq = 1;

    EventTicketingSystem() {
        seats.insert(new Seat("VIP-01", "VIP", 250));
        seats.insert(new Seat("VIP-02", "VIP", 250));
        seats.insert(new Seat("GLD-01", "Gold", 150));
        seats.insert(new Seat("GLD-02", "Gold", 150));
        seats.insert(new Seat("GEN-01", "General", 75));
        seats.insert(new Seat("GEN-02", "General", 75));
    }

    List<Seat> seatsInRange(double min, double max) {
        return seats.rangeSearch(new Seat("", "", min), new Seat("\uFFFF", "", max));
    }

    void addPerson(String name, int priority, double budget) {
        int id = nextId++;
        List<Seat> open = seatsInRange(0, budget);
        if (!open.isEmpty()) {
            Seat s = (priority == 1) ? open.get(open.size() - 1) : open.get(0);
            seats.delete(s);
            User u = new User(id, name, priority, nextSeq++, budget, s);
            confirmed.insert(u);
            byId.put(id, u);
            System.out.println("CONFIRMED: " + u);
        } else {
            User u = new User(id, name, priority, nextSeq++, budget, null);
            waitlist.offer(u);
            byId.put(id, u);
            System.out.println("WAITLISTED (#" + waitlist.size() + "): " + u);
        }
    }

    void deletePerson(String input) {
        User target = null;
        try {
            target = byId.get(Integer.parseInt(input));
        } catch (NumberFormatException e) {
            for (User u : byId.values()) if (u.name.equalsIgnoreCase(input)) { target = u; break; }
        }
        if (target == null) { System.out.println("User not found: " + input); return; }

        byId.remove(target.id);
        if (target.seat != null) {
            Seat freed = target.seat;
            confirmed.delete(target);
            System.out.println("DELETED: " + target.name + " (#" + target.id + "), freed " + freed);

            // Auto-promote first waitlisted user whose budget covers the freed seat
            User promoted = null;
            for (Iterator<User> it = waitlist.iterator(); it.hasNext(); ) {
                User cand = it.next();
                if (cand.budget >= freed.price) { it.remove(); promoted = cand; break; }
            }
            if (promoted != null) {
                promoted.seat = freed;
                confirmed.insert(promoted);
                System.out.println("AUTO-PROMOTED from waitlist: " + promoted);
            } else {
                seats.insert(freed);
            }
        } else {
            waitlist.remove(target);
            System.out.println("REMOVED from waitlist: " + target.name + " (#" + target.id + ")");
        }
    }

    void printStatus() {
        System.out.printf("%nConfirmed (%d | AVL height=%d, rotations=%d):%n",
                confirmed.size, confirmed.height(), confirmed.rotations);
        if (confirmed.size == 0) System.out.println("  (none)");
        else confirmed.inOrder().forEach(u -> System.out.println("  " + u));

        System.out.println("Available Seats (" + seats.size + "):");
        if (seats.size == 0) System.out.println("  (sold out)");
        else seats.inOrder().forEach(s -> System.out.println("  - " + s));

        System.out.println("Waitlist Queue (" + waitlist.size() + "):");
        if (waitlist.isEmpty()) System.out.println("  (empty)");
        else waitlist.forEach(u -> System.out.println("  " + u));
    }

    static void runBenchmark(int n) {
        List<User> data = new ArrayList<>(n);
        for (int i = 1; i <= n; i++) data.add(new User(i, "U" + i, 3, i, 300, null));

        AVLTree<User> avl = new AVLTree<>();
        long t0 = System.nanoTime();
        for (User u : data) avl.insert(u);
        double avlIns = (System.nanoTime() - t0) / 1e6;
        long t1 = System.nanoTime();
        for (int i = 0; i < n; i += 2) avl.contains(data.get(i));
        double avlSrch = (System.nanoTime() - t1) / 1e6;

        UnbalancedBST<User> bst = new UnbalancedBST<>();
        long b0 = System.nanoTime();
        for (User u : data) bst.insert(u);
        double bstIns = (System.nanoTime() - b0) / 1e6;
        long b1 = System.nanoTime();
        for (int i = 0; i < n; i += 2) bst.contains(data.get(i));
        double bstSrch = (System.nanoTime() - b1) / 1e6;

        System.out.printf("%nBenchmark (%d sequential sign-ups):%n", n);
        System.out.printf("  AVL Tree       -> insert: %6.2f ms | search: %5.2f ms | height: %d | rotations: %d%n",
                avlIns, avlSrch, avl.height(), avl.rotations);
        System.out.printf("  Unbalanced BST -> insert: %6.2f ms | search: %5.2f ms | height: %d | rotations: 0%n",
                bstIns, bstSrch, bst.height());
    }

    // ---- 5. Terminal Loop ----

    public static void main(String[] args) {
        Scanner sc = new Scanner(System.in);
        EventTicketingSystem sys = new EventTicketingSystem();
        System.out.println("=== Event Ticketing & Waitlist Manager ===");

        while (true) {
            System.out.println("\n1) Add  2) Delete  3) Seat Range  4) View All  5) Benchmark  6) Exit");
            System.out.print("> ");
            if (!sc.hasNextLine()) break;
            switch (sc.nextLine().trim()) {
                case "1" -> {
                    System.out.print("Name: "); String name = sc.nextLine().trim();
                    if (name.isEmpty()) break;
                    System.out.print("Tier (1=VIP, 2=Priority, 3=General) [3]: ");
                    int tier = parseInt(sc.nextLine(), 3);
                    if (tier < 1 || tier > 3) tier = 3;
                    System.out.print("Max budget ($) [300]: ");
                    double budget = parseDouble(sc.nextLine(), 300);
                    sys.addPerson(name, tier, budget);
                }
                case "2" -> {
                    System.out.print("User ID or Name to delete: ");
                    sys.deletePerson(sc.nextLine().trim());
                }
                case "3" -> {
                    System.out.print("Min price ($) [0]: "); double lo = parseDouble(sc.nextLine(), 0);
                    System.out.print("Max price ($) [300]: "); double hi = parseDouble(sc.nextLine(), 300);
                    List<Seat> found = sys.seatsInRange(Math.min(lo, hi), Math.max(lo, hi));
                    System.out.println(found.isEmpty() ? "No seats in range." : "Matching seats: " + found);
                }
                case "4" -> sys.printStatus();
                case "5" -> {
                    System.out.print("Simulated users [3000]: ");
                    int n = Math.max(100, Math.min(20000, parseInt(sc.nextLine(), 3000)));
                    runBenchmark(n);
                }
                case "6" -> { System.out.println("Goodbye!"); return; }
                default -> System.out.println("Enter 1-6.");
            }
        }
    }

    static int parseInt(String s, int def) {
        try { return Integer.parseInt(s.trim()); } catch (Exception e) { return def; }
    }

    static double parseDouble(String s, double def) {
        try { return Math.max(0, Double.parseDouble(s.trim())); } catch (Exception e) { return def; }
    }
}