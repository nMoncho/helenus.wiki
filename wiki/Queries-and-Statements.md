Helenus doesn't want to introduce a complex API to interact with Cassandra. We believe
the best way to do this is by using CQL, and not introduce another layer of abstraction there.

With this in mind, let's see how we can query Cassandra.

```scala mdoc:invisible
import com.datastax.oss.driver.api.core.CqlSession
import com.datastax.oss.driver.api.core.`type`.codec.TypeCodec
import net.nmoncho.helenus.docs.WikiHelper

import com.datastax.oss.driver.api.core.PagingIterable
import com.datastax.oss.driver.api.core.cql.Row
import com.datastax.oss.driver.internal.core.cql.DefaultRow
import net.nmoncho.helenus.internal.cql.ScalaPreparedStatement
import com.datastax.oss.driver.api.core.cql.ResultSet

import net.nmoncho.helenus.api.RowMapper

val cqlSession: CqlSession = WikiHelper.cqlSession

val table = "hotels_by_country"
WikiHelper.executeDDL(
    s"""CREATE TABLE IF NOT EXISTS hotels(
        |  country      TEXT,
        |  name         TEXT,
        |  capacity     INT,
        |  occupancy    INT,
        |  PRIMARY KEY (name)
        |)""".stripMargin
)

WikiHelper.executeDDL(
    s"""CREATE MATERIALIZED VIEW IF NOT EXISTS hotels_by_country AS
        |  SELECT * FROM hotels
        |  WHERE country IS NOT NULL AND name IS NOT NULL
        |  PRIMARY KEY (country, name)
        |WITH CLUSTERING ORDER BY (name ASC)""".stripMargin
)

WikiHelper.execute(
    "INSERT INTO hotels(country, name, capacity, occupancy) VALUES ('NL', 'Rotterdam Marriott', 1000, 800)"
)
```

## Usage
First we need to convert a [CqlSession](https://docs.datastax.com/en/drivers/java/latest/com/datastax/oss/driver/api/core/CqlSession.html) using the `toScala` method, and mark the
result implicit:

```scala mdoc:silent
import net.nmoncho.helenus._

implicit val session: CqlSessionExtension = cqlSession.toScala
```

## Queries as Functions
Helenus defines several extension methods to create queries:

```scala mdoc
val hotelsByName = "SELECT * FROM hotels WHERE name = ?".toCQL.prepare[String]

val resultSet = hotelsByName("Rotterdam Marriott").execute()

val result = resultSet.headOption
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

```scala mdoc
val shortHandRs = hotelsByName.execute("Rotterdam Marriott")

val shortHandResult = shortHandRs.headOption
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

```scala mdoc
val countryHotel =
    "SELECT country FROM hotels WHERE name = ?".toCQL
        .prepare[String]
        .as[String]

countryHotel.execute("Rotterdam Marriott").headOption
```

### Tuples
For tuples, we can use the `as` method like this:

```scala mdoc
val countryAndCapacityHotel =
    "SELECT country, capacity FROM hotels WHERE name = ?".toCQL
        .prepare[String]
        .as[(String, Int)]

countryAndCapacityHotel.execute("Rotterdam Marriott").headOption
```

### Case Classes
For case classes, we need to make an implicit `RowMapper` available, and
then use the `as` method like seen before:

```scala mdoc
case class Hotel(name: String, country: String, capacity: Int, occupancy: Int)

implicit val hotelRowMapper: RowMapper[Hotel] = RowMapper[Hotel]

hotelsByName.as[Hotel]
    .execute("Rotterdam Marriott")
    .headOption
```
