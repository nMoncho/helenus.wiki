```scala mdoc:invisible
import com.datastax.oss.driver.api.core.CqlSession
import com.datastax.oss.driver.api.core.`type`.codec.TypeCodec
import com.datastax.oss.driver.api.core.PagingIterable
import com.datastax.oss.driver.api.core.cql.Row
import com.datastax.oss.driver.internal.core.cql.DefaultRow
import com.datastax.oss.driver.api.core.cql.ResultSet

import net.nmoncho.helenus.api.RowMapper
import net.nmoncho.helenus.api.cql.ScalaPreparedStatement
import net.nmoncho.helenus.docs.WikiHelper

implicit val ec: scala.concurrent.ExecutionContext = scala.concurrent.ExecutionContext.global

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

Let's see how we can query Cassandra using `PreparedStatement` as functions


## Usage
First we need to mark a [CqlSession](https://docs.datastax.com/en/drivers/java/latest/com/datastax/oss/driver/api/core/CqlSession.html) implicit:

```scala mdoc:silent
import net.nmoncho.helenus._

implicit val session: CqlSession = cqlSession 
```


## Queries as Functions
Helenus defines several extension methods to create and prepare queries:

```scala mdoc
val hotelsByName = "SELECT * FROM hotels WHERE name = ?".toCQL.prepare[String]

val resultSet = hotelsByName("Rotterdam Marriott").execute()

val result = resultSet.nextOption()
```

Let's take this step by step:
- Queries are defined as String literals with a CQL syntax.
- These have to be extended with the `.toCQL` method.
- Then by using `prepare` we define how many parameters the statement has and what types does those parameters have.
  Here we obtain a `ScalaPreparedStatement`, a similar construction to [PreparedStatement](https://docs.datastax.com/en/drivers/java/latest/com/datastax/oss/driver/api/core/cql/PreparedStatement.html).
- When a query is prepared, we can treat it as function that will produce [BoundStatement](https://docs.datastax.com/en/drivers/java/latest/com/datastax/oss/driver/api/core/cql/BoundStatement.html) when all parameters are provided.
- We can decide whenever we want to execute these `BoundStatements`, which returns a `ResultSet`.
- Finally, we also have extension methods on [ResultSet](https://docs.datastax.com/en/drivers/java/latest/com/datastax/oss/driver/api/core/cql/ResultSet.html) to extract `Row`s from them.

There is also a short-hand syntax for executing a query:

```scala mdoc
val shortHandRs = hotelsByName.execute("Rotterdam Marriott")

val shortHandResult = shortHandRs.nextOption()
```

After a statement is prepared, Helenus will check at runtime if the provided parameters types
match what the database is expecting. If these don't match, a warning will be logged.


## Asynchronous Execution

We can also define and execute statement asynchronously (ie. with `Future`s):

```scala mdoc
val hotelsByNameAsync = "SELECT * FROM hotels_async WHERE name = ?".toCQL.prepareAsync[String]

val resultAsync = for {
  query <- hotelsByNameAsync
  resultSet <- query.executeAsync("Rotterdam Marriott")
} yield resultSet.currPage.nextOption()
```

Let's take this step by step:
- Queries are again defined as String literals with a CQL syntax, and are extended with `.toCQL`.
- Then by using `prepareAsync` we define how many and what types does those,
  parameters have. This returns a `Future[ScalaPreparedStatement]`.
- When a query is prepared, we can execute it whenever we see fit using the short-hand method `executeAsync`.


## Iterating and Extracting Results

Defining and executing queries is one part of the story. The other part is how we make sense
of the [`Row`](https://docs.datastax.com/en/drivers/java/latest/com/datastax/oss/driver/api/core/cql/Row.html)s
we get out of these queries.

We can [iterate](Iterating-Results) results using some extension methods, and we can map
rows to a more meaningful [result](Extracting-Results) using `RowMapper`s.
