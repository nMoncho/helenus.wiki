# Benchmarks

These plots are the output of running [JMH](https://github.com/openjdk/jmh) on the project. Smaller bars are better (faster, more operations per second).

## Codec Benchmarks

These benchmarks compare performance against the `baseline` implementation (ie. the Java codec coming from the driver).

### ByteCodecBenchmark
![net.nmoncho.helenus.bench.ByteCodecBenchmark](plots/net.nmoncho.helenus.bench.ByteCodecBenchmark.svg)

### DoubleCodecBenchmark
![net.nmoncho.helenus.bench.DoubleCodecBenchmark](plots/net.nmoncho.helenus.bench.DoubleCodecBenchmark.svg)

### FloatCodecBenchmark
![net.nmoncho.helenus.bench.FloatCodecBenchmark](plots/net.nmoncho.helenus.bench.FloatCodecBenchmark.svg)

### IntCodecBenchmark
![net.nmoncho.helenus.bench.IntCodecBenchmark](plots/net.nmoncho.helenus.bench.IntCodecBenchmark.svg)

### LongCodecBenchmark
![net.nmoncho.helenus.bench.LongCodecBenchmark](plots/net.nmoncho.helenus.bench.LongCodecBenchmark.svg)

### ShortCodecBenchmark
![net.nmoncho.helenus.bench.ShortCodecBenchmark](plots/net.nmoncho.helenus.bench.ShortCodecBenchmark.svg)

### TupleCodecBenchmark
![net.nmoncho.helenus.bench.TupleCodecBenchmark](plots/net.nmoncho.helenus.bench.TupleCodecBenchmark.svg)

### ListCodecBenchmark
![net.nmoncho.helenus.bench.collection.ListCodecBenchmark](plots/net.nmoncho.helenus.bench.collection.ListCodecBenchmark.svg)

### MapCodecBenchmark
![net.nmoncho.helenus.bench.collection.MapCodecBenchmark](plots/net.nmoncho.helenus.bench.collection.MapCodecBenchmark.svg)

### SeqCodecBenchmark
![net.nmoncho.helenus.bench.collection.SeqCodecBenchmark](plots/net.nmoncho.helenus.bench.collection.SeqCodecBenchmark.svg)

### SetCodecBenchmark
![net.nmoncho.helenus.bench.collection.SetCodecBenchmark](plots/net.nmoncho.helenus.bench.collection.SetCodecBenchmark.svg)

### VectorCodecBenchmark
![net.nmoncho.helenus.bench.collection.VectorCodecBenchmark](plots/net.nmoncho.helenus.bench.collection.VectorCodecBenchmark.svg)

## CQL Validator
The `CqlValidator` is used to check CQL queries at compile-time using ANTLR4. Since this impacts compilation times we want this to be fast.

Here are a list of DDL and DML:

![net.nmoncho.helenus.bench.cql.CqlValidatorBenchmark](plots/net.nmoncho.helenus.bench.cql.CqlValidatorBenchmark.svg)
