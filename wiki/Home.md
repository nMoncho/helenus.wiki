![main status](https://github.com/nMoncho/helenus/actions/workflows/main.yaml/badge.svg)
[![Maven Central 2.13](https://maven-badges.herokuapp.com/maven-central/net.nmoncho/helenus-core_2.13/badge.svg)](https://maven-badges.herokuapp.com/maven-central/net.nmoncho/helenus-core_2.13)

Helenus is collection of Scala utilities for Apache Cassandra. Its goal is to
make interacting with Cassandra easier, in a type-safe manner, while trying to
avoid introducing a complex API.

**Note**: The API is still experimental, and will probably stabilize in `v1.0.0`.

## Installation

Include the library into you project definition:

```scala
libraryDependencies += "net.nmoncho" %% "helenus-core" % "@VERSION@"
```

## Queries and Statements

Helenus allows users to defined queries and statements in two ways:
as functions, or as interpolated queries.

### Queries and Statements, as Functions
To learn how to query with Helenus, see [Queries and Statements](Queries-and-Statements).
And for using the asynchronous API, see [Queries and Statements (Async)](Queries-and-Statements-(Async)).

### Queries and Statements, as Interpolated Queries
To learn how to query with Helenus, see [Queries and Statements](Queries-and-Statements-Interpolated).
And for using the asynchronous API, see [Queries and Statements (Async)](Queries-and-Statements-Interpolated-(Async)).

## Codecs
For documentation on [TypeCodec](https://docs.datastax.com/en/drivers/java/latest/com/datastax/oss/driver/api/core/type/codec/TypeCodec.html), see [Codecs](Codecs).

## Akka
For Akka Streams integration, see [Akka](Akka).

## Pekko
For Pekko Streams integration, see [Pekko](Pekko).
