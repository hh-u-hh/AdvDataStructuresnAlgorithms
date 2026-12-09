# Dynamic Event Ticketing & Waitlist Manager

## Project Overview

**Dynamic Event Ticketing & Waitlist Manager** is a Java command-line application that manages confirmed event attendees, available seats, and a waitlist.

The project demonstrates practical use of data structures:

- An **AVL self-balancing binary search tree** stores confirmed users and available seats.
- An **AVL range search** finds seats within a price range.
- A **FIFO queue** (`LinkedList`) stores waitlisted users.
- A **HashMap** provides quick lookup of users by ID.
- An **unbalanced BST** is included for a head-to-head performance benchmark.

A simplified seat inventory and attendee list are created when the program starts:

- 2 VIP seats at $250
- 2 Gold seats at $150
- 2 General seats at $75

## Presentation Summary

The application supports:

1. Adding an attendee
2. Deleting an attendee or waitlisted user
3. Searching seats by minimum and maximum price
4. Viewing confirmed users, available seats, and the waitlist
5. Running an AVL Tree versus BST benchmark
6. Automatically promoting a suitable waitlisted user when a seat is released

---

## How the AVL Tree Works

A binary search tree stores values according to the `compareTo` method:

- Smaller values go to the left.
- Larger values go to the right.
- Equal values are not inserted twice.

An ordinary BST can become unbalanced. For example, inserting ordered values sequentially can make it resemble a linked list. Searching would then take up to $O(n)$ time.

An **AVL Tree** prevents this problem. After every insertion or deletion, the tree calculates each affected node's height and balance factor:

$$
\text{Balance Factor} = \text{height(left)} - \text{height(right)}
$$

For an AVL tree, the balance factor must be $-1$, $0$, or $1$. If it is less than $-1$ or greater than $1$, the tree is rotated.

```java
int h(Node<T> n) {
    return n == null ? 0 : n.h;
}

int bf(Node<T> n) {
    return n == null ? 0 : h(n.left) - h(n.right);
}

void fix(Node<T> n) {
    n.h = 1 + Math.max(h(n.left), h(n.right));
}
```

### Node Structure

Each AVL node contains a value, references to its left and right children, and its height.

```java
static class Node<T> {
    T val;
    Node<T> left, right;
    int h = 1;

    Node(T v) {
        val = v;
    }
}
```

### AVL Rotations

A rotation changes the node relationships while maintaining binary search tree ordering.

#### Right Rotation

A right rotation repairs a left-heavy node.

```java
Node<T> rotRight(Node<T> y) {
    Node<T> x = y.left;
    y.left = x.right;
    x.right = y;

    fix(y);
    fix(x);
    rotations++;

    return x;
}
```

#### Left Rotation

A left rotation repairs a right-heavy node.

```java
Node<T> rotLeft(Node<T> x) {
    Node<T> y = x.right;
    x.right = y.left;
    y.left = x;

    fix(x);
    fix(y);
    rotations++;

    return y;
}
```

### Balancing After an Update

The `balance` method handles the four AVL cases:

- **LL:** right rotate
- **RR:** left rotate
- **LR:** left rotate the left child, then right rotate
- **RL:** right rotate the right child, then left rotate

```java
Node<T> balance(Node<T> n) {
    fix(n);
    int b = bf(n);

    // Left-heavy
    if (b > 1) {
        if (bf(n.left) < 0)
            n.left = rotLeft(n.left); // LR case
        return rotRight(n);           // LL case
    }

    // Right-heavy
    if (b < -1) {
        if (bf(n.right) > 0)
            n.right = rotRight(n.right); // RL case
        return rotLeft(n);               // RR case
    }

    return n;
}
```

### AVL Insertion

Insertion follows normal BST rules. If the key is smaller, it is inserted into the left subtree; if larger, it is inserted into the right subtree. Duplicate values are ignored.

```java
Node<T> ins(Node<T> n, T v) {
    if (n == null) {
        size++;
        return new Node<>(v);
    }

    int c = v.compareTo(n.val);

    if (c < 0)
        n.left = ins(n.left, v);
    else if (c > 0)
        n.right = ins(n.right, v);
    else
        return n;

    return balance(n);
}
```

### AVL Deletion

Deletion removes a matching node. If the node has two children, the project replaces its value with the smallest value in the right subtree, then deletes that successor.

```java
Node<T> del(Node<T> n, T v) {
    if (n == null)
        return null;

    int c = v.compareTo(n.val);

    if (c < 0)
        n.left = del(n.left, v);
    else if (c > 0)
        n.right = del(n.right, v);
    else {
        if (n.left == null || n.right == null) {
            size--;
            return n.left != null ? n.left : n.right;
        }

        Node<T> s = n.right;
        while (s.left != null)
            s = s.left;

        n.val = s.val;
        n.right = del(n.right, s.val);
    }

    return balance(n);
}
```

## AVL Search and Range Search

### Standard Search

The contains operation descends the tree by comparing the target with the current value. Because AVL height remains logarithmic, this is efficient.

```java
boolean contains(T v) {
    for (Node<T> c = root; c != null; ) {
        int cmp = v.compareTo(c.val);

        if (cmp == 0)
            return true;

        c = cmp < 0 ? c.left : c.right;
    }

    return false;
}
```

### Seat Range Search

When finding seats in a price range, the tree prunes subtrees that cannot contain matching values.

```java
void range(Node<T> n, T lo, T hi, List<T> out) {
    if (n == null)
        return;

    if (n.val.compareTo(lo) > 0)
        range(n.left, lo, hi, out);

    if (n.val.compareTo(lo) >= 0 && n.val.compareTo(hi) <= 0)
        out.add(n.val);

    if (n.val.compareTo(hi) < 0)
        range(n.right, lo, hi, out);
}
```

The `seatsInRange` method creates temporary `Seat` bounds and calls the range search:

```java
List<Seat> seatsInRange(double min, double max) {
    return seats.rangeSearch(
        new Seat("", "", min),
        new Seat("\uFFFF", "", max)
    );
}
```

## Comparing User and Seat Values

The generic AVL Tree depends on `Comparable<T>` objects.

### Seat Comparison

Seats are ordered by price, then by seat code. This makes in-order traversal return seats from lowest to highest price.

```java
record Seat(String code, String tier, double price)
        implements Comparable<Seat> {

    public int compareTo(Seat o) {
        int c = Double.compare(price, o.price);
        return c != 0 ? c : code.compareTo(o.code);
    }
}
```

### Confirmed Attendee Comparison

Confirmed users are ordered primarily by priority and secondarily by arrival sequence:

1. VIP
2. Priority
3. General

```java
public int compareTo(User o) {
    if (priority != o.priority)
        return Integer.compare(priority, o.priority);

    return Long.compare(seq, o.seq);
}
```

## Ticketing Workflow

### Adding an Attendee

When a person is added:

1. A unique ID is assigned.
2. Available seats are searched within the person's budget.
3. If a seat is available, it is removed from the seat AVL and inserted into the confirmed-user AVL.
4. If no suitable seat exists, the person is added to the FIFO waitlist.

```java
void addPerson(String name, int priority, double budget) {
    int id = nextId++;
    List<Seat> open = seatsInRange(0, budget);

    if (!open.isEmpty()) {
        Seat s = (priority == 1)
                ? open.get(open.size() - 1)
                : open.get(0);

        seats.delete(s);

        User u = new User(id, name, priority,
                nextSeq++, budget, s);

        confirmed.insert(u);
        byId.put(id, u);
    } else {
        User u = new User(id, name, priority,
                nextSeq++, budget, null);

        waitlist.offer(u);
        byId.put(id, u);
    }
}
```

VIP users receive the highest-priced seat they can afford. General and priority users receive the lowest-priced available seat within budget.

### Waitlist Promotion

The waitlist is a standard `Queue<User>` based on `LinkedList`. This means users are normally handled in first-in, first-out order.

When a confirmed attendee deletes their booking:

1. Their seat is returned or assigned to a waitlisted person.
2. The waitlist is scanned from the front.
3. The first person whose budget is high enough receives the seat.
4. The promoted user is inserted into the confirmed AVL.
5. If nobody qualifies, the seat is inserted back into the available-seat AVL.

```java
User promoted = null;

for (Iterator<User> it = waitlist.iterator(); it.hasNext(); ) {
    User cand = it.next();

    if (cand.budget >= freed.price) {
        it.remove();
        promoted = cand;
        break;
    }
}

if (promoted != null) {
    promoted.seat = freed;
    confirmed.insert(promoted);
} else {
    seats.insert(freed);
}
```

## Benchmark: AVL vs. Unbalanced BST

The benchmark inserts sequential `User` values into both structures and measures:

- Insertion time
- Search time
- Final tree height
- AVL rotation count

Sequential values tend to create a skewed unbalanced BST. The AVL Tree repairs itself after each insertion.

```java
AVLTree<User> avl = new AVLTree<>();
UnbalancedBST<User> bst = new UnbalancedBST<>();

for (User u : data)
    avl.insert(u);

for (User u : data)
    bst.insert(u);
```

## Data Structure Complexity

| Operation | AVL Tree | Queue / HashMap |
|---|---:|---:|
| Insertion | $O(\log n)$ | Queue offer: $O(1)$ |
| Search | $O(\log n)$ | HashMap lookup: average $O(1)$ |
| Deletion | $O(\log n)$ | Waitlist removal: $O(n)$ |
| Range search | $O(k + \log n)$ approximately | Not applicable |
| In-order traversal | $O(n)$ | Queue traversal: $O(n)$ |

Here, $n$ is the number of stored elements and $k$ is the number of values returned by a range search.

## How to Run the Program

### Requirements

- Java Development Kit (JDK) 17 or newer
- A terminal or IDE terminal
- `EventTicketingSystem.java`

### Compile and Run

Open a terminal in the project directory and run:

```bash
javac EventTicketingSystem.java
java EventTicketingSystem
```

### Run as a Java Source File

Some JDK installations also support launching a single source file directly:

```bash
java EventTicketingSystem.java
```

## Menu Walkthrough

When the program starts, it displays:

```text
=== Event Ticketing & Waitlist Manager ===

1) Add  2) Delete  3) Seat Range  4) View All  5) Benchmark  6) Exit
```

### 1 — Add an Attendee

Enter:

- Name
- Priority: `1` for VIP, `2` for Priority, or `3` for General
- Maximum ticket budget

Example:

```text
Name: Alice
Tier (1=VIP, 2=Priority, 3=General) [3]: 1
Max budget ($) [300]: 250
```

The seat is confirmed if a seat is available within the budget. Otherwise, the user enters the waitlist.

### 2 — Delete an Attendee

Enter either:

- The numeric user ID, or
- The attendee's name

A released seat is offered to a waitlisted user whose budget covers the seat price.

### 3 — Search by Seat Price

Enter a minimum and maximum price.

Example:

```text
Min price ($) [0]: 100
Max price ($) [300]: 200
```

### 4 — View Status

The status screen shows:

- Confirmed users
- AVL height and rotation count
- Available seats
- Users currently waiting in the queue

### 5 — Benchmark

Enter the number of sequential users to simulate. The default is `3000`, and the program limits the value to 100–20,000.

The benchmark reports:

- AVL insertion and search time
- BST insertion and search time
- Final heights
- Number of AVL rotations

### 6 — Exit

Ends the program.

## Example Test Flow

1. Add a VIP attendee with a $250 budget.
2. Add a General attendee with a $75 budget.
3. Add enough users to fill the remaining seats.
4. Use **View All** to inspect the confirmed attendees and waitlist.
5. Delete the attendee holding the $75 seat.
6. Observe the automatic waitlist promotion.
7. Run the benchmark with `3000` users.

## Project Structure

The project is implemented in one Java file:

```text
EventTicketingSystem.java
PROJECT_PRESENTATION.md
```

The main sections of the Java source are:

- Data models: `Seat` and `User`
- Generic AVL Tree
- Unbalanced BST benchmark implementation
- Ticketing state and operations
- FIFO waitlist queue
- Command-line menu
- Benchmark and utility methods

## Key Presentation Points

- AVL Trees combine BST ordering with strict height balancing.
- Rotations restore balance after insertions and deletions.
- `O(log n)` AVL operations outperform a degraded BST for ordered data.
- Generic values use `Comparable<T>` to support both users and seats.
- Range search avoids visiting unrelated branches.
- The queue preserves waitlist arrival order.
- A HashMap enables fast lookup for deletion by ID.
