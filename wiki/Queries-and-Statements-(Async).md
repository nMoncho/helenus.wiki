The asynchronous API is similar to its _synchronous_ counterpart, for most of it. As 
defined in the DSE Java Driver, we can either `prepareAsync` or `executeAsync`. The
same can be done with Helenus. The difference comes primarily extracting query results.

We build this guide on top of the previous, if you haven't checked that one, please
read the [synchronous counterpart](Queries-and-Statements) of this guide first.

```scala mdoc:invisible
import com.datastax.oss.driver.api.core.CqlSession
import com.datastax.oss.driver.api.core.`type`.codec.TypeCodec
import net.nmoncho.helenus.docs.WikiHelper

import com.datastax.oss.driver.api.core.PagingIterable
import com.datastax.oss.driver.api.core.cql.Row
import com.datastax.oss.driver.internal.core.cql.DefaultRow
import net.nmoncho.helenus.internal.cql.ScalaPreparedStatement
import com.datastax.oss.driver.api.core.cql.ResultSet

import scala.concurrent.ExecutionContext.Implicits.global
import scala.concurrent.duration.DurationInt

import net.nmoncho.helenus.api.RowMapper

val cqlSession: CqlSession = WikiHelper.cqlSession

val table = "hotels_by_country_async"
WikiHelper.executeDDL(
    s"""CREATE TABLE IF NOT EXISTS hotels_async(
        |  country      TEXT,
        |  name         TEXT,
        |  capacity     INT,
        |  occupancy    INT,
        |  PRIMARY KEY (name)
        |)""".stripMargin
)

WikiHelper.executeDDL(
    s"""CREATE MATERIALIZED VIEW IF NOT EXISTS hotels_by_country_async AS
        |  SELECT * FROM hotels_async
        |  WHERE country IS NOT NULL AND name IS NOT NULL
        |  PRIMARY KEY (country, name)
        |WITH CLUSTERING ORDER BY (name ASC)""".stripMargin
)

WikiHelper.execute(
    "INSERT INTO hotels_async(country, name, capacity, occupancy) VALUES ('NL', 'Rotterdam Marriott', 1000, 800)"
)
```

## Usage
First we need to convert a [CqlSession](https://docs.datastax.com/en/drivers/java/latest/com/datastax/oss/driver/api/core/CqlSession.html) using the `toScala` method, and mark the
result implicit:

```scala mdoc:silent
import net.nmoncho.helenus._

implicit val session: CqlSessionExtension = cqlSession.toScala
```

## Queries
Helenus defines several extension methods to create queries:

```scala mdoc
val hotelsByName = "SELECT * FROM hotels_async WHERE name = ?".toCQL.prepareAsync[String]

val result = for {
  query <- hotelsByName
  resultSet <- query.executeAsync("Rotterdam Marriott")
} yield resultSet.currPage.nextOption
```

Let's take this step by step:
- Queries are defined as String literals with a CQL syntax, and are extended with `.toCQL`,
  just like with the _sync_ API.
- Then by using `prepareAsync` we define how many and what types does those,
  parameters have. This returns a `Future[ScalaPreparedStatement]`.
  As mentioned before, this is a similar construction to [PreparedStatement](https://docs.datastax.com/en/drivers/java/latest/com/datastax/oss/driver/api/core/cql/PreparedStatement.html).
- When a query is prepared, we can execute it whenever we see fit. In our _async_ API we
  cannot treat a `ScalaPreparedStatement` as a function, that's reserved for the _sync_ API.

  We can still mix-and-match `prepare` with `executeAsync`, and `prepareAsync` with `execute`.
- Finally, we also have extension methods on [MappedAsyncPagingIterable](https://docs.datastax.com/en/drivers/java/latest/com/datastax/oss/driver/api/core/MappedAsyncPagingIterable.html) to extract `Row` from them.

### Queries as Pages
The API defined by [AsyncPagingIterable](https://docs.datastax.com/en/drivers/java/latest/com/datastax/oss/driver/api/core/AsyncPagingIterable.html) and [MappedAsyncPagingIterable](https://docs.datastax.com/en/drivers/java/latest/com/datastax/oss/driver/api/core/MappedAsyncPagingIterable.html) uses pages to traverse through query results.
Helenus follows the same pattern, offering `currPage` and `nextPage` to obtain an
`Iterator[Row]`. A way to think about `AsyncPagingIterable` is that it's an `Iterator` of `Iterator`.

Each page is fetched asynchronously, but we also offer a way to emulate a _sync_ API on top
of the _async_ API:

```scala mdoc
val iterator = for {
  query <- hotelsByName
  resultSet <- query.executeAsync("Rotterdam Marriott")
} yield resultSet.iter(5.second)

iterator.map(_.nextOption)
```

In this example, `iterator` will work like a synchronous iterator, fetching the next
page when it exhaust all values in the current one. The `timeout` parameter is used to
block the call to get the next page.
