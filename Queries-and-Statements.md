Helenus doesn't want to introduce a complex API to interact with Cassandra. We believe
the best way to do this is by using CQL, and not introduce another layer of abstraction there.

With this in mind, let's see how we can query Cassandra.


## Usage
First we need to convert a [CqlSession](https://docs.datastax.com/en/drivers/java/latest/com/datastax/oss/driver/api/core/CqlSession.html) using the `toScala` method, and mark the
result implicit:

```scala
import net.nmoncho.helenus._

implicit val session: CqlSession = cqlSession
```

## Queries as Functions
Helenus defines several extension methods to create queries:

```scala
val hotelsByName = "SELECT * FROM hotels WHERE name = ?".toCQL.prepare[String]
// hotelsByName: internal.cql.ScalaPreparedStatement1[String, Row] = net.nmoncho.helenus.internal.cql.ScalaPreparedStatement1@6177b758

val resultSet = hotelsByName("Rotterdam Marriott").execute()
// resultSet: ResultSet = com.datastax.oss.driver.internal.core.cql.SinglePageResultSet@ed6f37f

val result = resultSet.nextOption()
// result: Option[Row] = Some(
//   value = com.datastax.oss.driver.internal.core.cql.DefaultRow@66a69aad
// )
```

Let's take this step by step:
- Queries are defined as String literals with a CQL syntax.
- These have to be extended with `.toCQL`.
- Then by using `prepare` we define how many and what types does those parameters have.
  Here we obtain a `ScalaPreparedStatement`, a similar construction to [PreparedStatement](https://docs.datastax.com/en/drivers/java/latest/com/datastax/oss/driver/api/core/cql/PreparedStatement.html).
- When a query is prepared, we can treat them as function that will produce [BoundStatement](https://docs.datastax.com/en/drivers/java/latest/com/datastax/oss/driver/api/core/cql/BoundStatement.html) when all parameters are provided.
- We can decide whenever we want to execute these `BoundStatements`.
- Finally, we also have extension methods on [ResultSet](https://docs.datastax.com/en/drivers/java/latest/com/datastax/oss/driver/api/core/cql/ResultSet.html) to extract
  `Row` from them.

Query parameters don't have to be boxed or converted, like we do on [PreparedStatement#bind](https://docs.datastax.com/en/drivers/java/latest/com/datastax/oss/driver/api/core/cql/PreparedStatement.html#bind-java.lang.Object...-). As long as
there is an implicit `TypeCodec` for that parameter, then Helenus will know how to use
that parameter. To read more about codecs, please go to [Codecs](Codecs).

There is a short-hand syntax for executing a query:

```scala
val shortHandRs = hotelsByName.execute("Rotterdam Marriott")
// shortHandRs: PagingIterable[Row] = com.datastax.oss.driver.internal.core.PagingIterableWrapper@312155b1

val shortHandResult = shortHandRs.nextOption()
// shortHandResult: Option[Row] = Some(
//   value = com.datastax.oss.driver.internal.core.cql.DefaultRow@20ded776
// )
```

There are alternatives to execute these queries asynchronously, with `executeAsync`, and reactively, with `executeReactive`.

## Extracting Results
Defining and executing queries is one part of the story. The other is mapping query
results to Scala types. With Helenus, there are three ways to extract these results:

- Simple types: When we want to query only one column.
- Tuples: When we want to query multiple columns, but we want to create a specialized
  record for this (ie. `case class`).
- Case Class: When we want to query multiple columns, and we have a specialized record.

All these rely on a implicit `RowMapper` being available.

### Simple Types
For simple types, we can use the `as` method like this:

```scala
val countryHotel =
    "SELECT country FROM hotels WHERE name = ?".toCQL
        .prepare[String]
        .as[String]
// countryHotel: internal.cql.ScalaPreparedStatement1[String, String] = net.nmoncho.helenus.internal.cql.ScalaPreparedStatement1@4268a78a

countryHotel.execute("Rotterdam Marriott").nextOption()
// res3: Option[String] = Some(value = "NL")
```

### Tuples
For tuples, we can use the `as` method like this:

```scala
val countryAndCapacityHotel =
    "SELECT country, capacity FROM hotels WHERE name = ?".toCQL
        .prepare[String]
        .as[(String, Int)]
// countryAndCapacityHotel: internal.cql.ScalaPreparedStatement1[String, (String, Int)] = net.nmoncho.helenus.internal.cql.ScalaPreparedStatement1@2a8d65eb

countryAndCapacityHotel.execute("Rotterdam Marriott").nextOption()
// res4: Option[(String, Int)] = Some(value = ("NL", 1000))
```

### Case Classes
For case classes, we need to make an implicit `RowMapper` available, and
then use the `as` method like seen before:

```scala
case class Hotel(name: String, country: String, capacity: Int, occupancy: Int)

implicit val hotelRowMapper: RowMapper[Hotel] = RowMapper[Hotel]
// hotelRowMapper: RowMapper[Hotel] = net.nmoncho.helenus.internal.CaseClassRowMapperDerivation$$anonfun$net$nmoncho$helenus$internal$CaseClassRowMapperDerivation$$$nestedInanonfun$genericCCRowMapperBuilder$1$1@470921f0

hotelsByName.as[Hotel]
    .execute("Rotterdam Marriott")
    .nextOption()
// res5: Option[Hotel] = Some(
//   value = Hotel(
//     name = "Rotterdam Marriott",
//     country = "NL",
//     capacity = 1000,
//     occupancy = 800
//   )
// )
```
