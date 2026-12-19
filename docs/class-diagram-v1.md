# Class diagram v1 (engine) — B16

Pattern đánh dấu: Strategy (SalesIndex + 4 lớp), Template Method (AbstractSalesIndex),
Factory (IndexFactory), Command (UpdateCommand, AppendCommand, CommandHistory). Observer: phía GUI (Quang Minh).

```mermaid
classDiagram
    class SalesIndex {
        <<interface>>
        +build(long[] values)
        +update(int day, long newValue)
        +append(long value)
        +rangeSum(int l, int r) long
        +size() int
        +capacity() int
        +name() String
        +removeLast()
        +getStats() OpStats
    }
    class AbstractSalesIndex {
        <<abstract>>
        #capacity int
        #size int
        #touched long
        #doBuild()
        #doUpdate()
        #doAppend()
        #doRangeSum()
        #memoryBytes() long
    }
    class NaiveScan
    class PrefixSum
    class FenwickTree
    class SegmentTree
    class OpStats {
        +lastOperation String
        +elementsTouched long
        +lastLatencyNanos long
        +indexMemoryBytes long
        +trace int[]
        +traceTruncated boolean
    }
    class IndexFactory {
        +create(Type) SalesIndex
        +create(String) SalesIndex
    }
    class Command {
        <<interface>>
        +execute()
        +undo()
        +describe() String
    }
    class UpdateCommand
    class AppendCommand
    class CommandHistory {
        +execute(Command)
        +undo() Command
        +redo() Command
    }
    SalesIndex <|.. AbstractSalesIndex : Strategy
    AbstractSalesIndex <|-- NaiveScan
    AbstractSalesIndex <|-- PrefixSum
    AbstractSalesIndex <|-- FenwickTree
    AbstractSalesIndex <|-- SegmentTree
    AbstractSalesIndex --> OpStats
    IndexFactory ..> SalesIndex : creates (Factory)
    Command <|.. UpdateCommand
    Command <|.. AppendCommand
    UpdateCommand --> SalesIndex : receiver
    AppendCommand --> SalesIndex : receiver
    CommandHistory o-- Command : undo/redo stacks
```

| Strategy | update | rangeSum | Memory (long[]) |
|---|---|---|---|
| NaiveScan | O(1) | O(N) | cap*8+16 |
| PrefixSum | O(N) | O(1) | (cap+1)*8+16 |
| FenwickTree | O(log N) | O(log N) | (cap+1)*8+16 |
| SegmentTree | O(log N) | O(log N) | 2*leaves*8+16 |
