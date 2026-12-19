# Trúc Phương's report part: data structures, complexity, class design, design patterns

## 1. Data structures

The system answers inclusive range-sum queries over daily sales (1-based [L, R]) on 100,000 days, while the data is still being edited (`update`) and extended (`append`). Sales are stored as `long`, so every strategy returns exactly the same result, even though they add the numbers in a different order.

| Strategy | Structure | Idea |
|---|---|---|
| Naive Scan | `long[]` | Walk from L to R. This is the correctness reference every other strategy must match |
| Prefix Sum | `long[]` of length cap+1 | `prefix[i]` = sum of days 1..i. Range sum = `prefix[R] - prefix[L-1]` |
| Fenwick Tree | `long[]` of length cap+1 | `tree[i]` holds the sum of the range `[i - lowbit(i) + 1, i]`. Move up with `i += i & -i`, move down with `i -= i & -i` |
| Segment Tree | `long[]` of length 2·leaves, bottom-up | Leaf for a day sits at `leaves + day - 1`; a parent is the sum of its two children. Queries use a half-open interval `[lo, hi)` with no recursion |

Capacity is pre-allocated at 2^17 = 131,072 slots, so `append` is just an update of the next free slot (an unused slot is always 0). Undoing an `append` uses `removeLast()`: it sets the last slot back to 0 and decreases `size`, so the invariant "unused slot = 0" still holds.

Fenwick and Prefix Sum keep no separate value array. The old value of a day is the difference of two prefix sums, and that cost is included in the work counter.

## 2. Complexity (N = number of days, cap = capacity)

| Strategy | build | update | append | rangeSum | Index memory |
|---|---|---|---|---|---|
| Naive Scan | O(N) | O(1) | O(1) | O(R-L+1), worst case O(N) | cap·8 + 16 B |
| Prefix Sum | O(N) | O(N - day), worst case O(N) | O(1) | O(1), 2 reads | (cap+1)·8 + 16 B |
| Fenwick Tree | O(cap) | O(log cap) | O(log cap) | O(log cap) | (cap+1)·8 + 16 B |
| Segment Tree | O(N + leaves) | O(log leaves) | O(log leaves) | O(log leaves) | 2·leaves·8 + 16 B |

With cap = 131,072, log₂(cap) = 17. A tree operation touches about 17 nodes at most. A Fenwick `update` touches about twice that, because it first reads the old value (two prefix walks) and then adds the delta. Measured example: a Prefix Sum `update` of day 1 touches 2 + N cells, which is 100,002 cells on 100k days. All of these numbers come from the `OpStats.elementsTouched` counter, not from estimates.

Trade-offs. Prefix Sum reads in O(1) but edits in O(N), so it only wins when the data is almost read-only. The two trees keep both reads and edits at O(log N). The Segment Tree uses about twice the memory of the Fenwick tree, but it extends to merge operations other than sum. The Fenwick tree is more compact and has a smaller constant factor.

## 3. Measurement and operation trace

`AbstractSalesIndex` (Template Method) wraps every public operation: it validates input, resets the counter, times the call with `System.nanoTime()`, and records into `OpStats` the operation name, the number of cells or nodes touched, the latency, and the exact memory (length·8 + 16 bytes per `long[]`).

The trace (`OpStats.trace`) lists the array cells (Naive, Prefix, Fenwick; 1-based) or heap node ids (Segment Tree; root = 1) in the order they were touched. It keeps at most the first 64 entries and sets `traceTruncated = true` if there were more. The GUI uses it to draw the update trace. Example: a Fenwick `rangeSum(2, 4)` on 5 days has the trace `[4, 1]`.

## 4. Design patterns (where each one is used in the code)

| Pattern | Classes | Role |
|---|---|---|
| Strategy | `SalesIndex` + `NaiveScan`, `PrefixSum`, `FenwickTree`, `SegmentTree` | Four interchangeable algorithms behind one interface; the GUI and the benchmark do not know which one is active |
| Template Method | `AbstractSalesIndex` | Shared skeleton (validation, timing, stats). Subclasses only write `doBuild/doUpdate/doAppend/doRangeSum` |
| Factory | `IndexFactory` | Creates a strategy from a `Type` or a display name ("Fenwick Tree"); used by the strategy selector |
| Command | `Command`, `UpdateCommand`, `AppendCommand`, `CommandHistory` | Each edit is an object that can be executed and undone. Two stacks give undo/redo. `UpdateCommand` reads the old value before its first run. A command with invalid input throws and never enters the history |
| Observer | `SalesDataset`, `SalesListener`, the views (GUI side, Quang Minh) | Views redraw themselves when the data changes |

## 5. Related tests

`FactoryCommandTraceTest` checks that:
- the factory builds the right class and rejects unknown names;
- undo/redo reproduces the catalog example (12 → 15 → 12 → 15) on all four strategies;
- undo/redo works for `append`;
- a new command clears the redo stack, and an invalid command leaves the history unchanged;
- 2,000 random steps (append, update, undo, redo) per strategy match NaiveScan;
- the trace matches the work counter and is cut at 64 entries.
