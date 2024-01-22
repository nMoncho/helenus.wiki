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

val table = "hotels_by_country_cql"
WikiHelper.executeDDL(
    s"""CREATE TABLE IF NOT EXISTS hotels_cql(
        |  country      TEXT,
        |  name         TEXT,
        |  capacity     INT,
        |  occupancy    INT,
        |  PRIMARY KEY (name)
        |)""".stripMargin
)

WikiHelper.executeDDL(
    s"""CREATE MATERIALIZED VIEW IF NOT EXISTS hotels_by_country_cql AS
        |  SELECT * FROM hotels_cql
        |  WHERE country IS NOT NULL AND name IS NOT NULL
        |  PRIMARY KEY (country, name)
        |WITH CLUSTERING ORDER BY (name ASC)""".stripMargin
)

WikiHelper.execute(
    "INSERT INTO hotels_cql(country, name, capacity, occupancy) VALUES ('NL', 'Rotterdam Marriott', 1000, 800)"
)
```

Let's see how we can define queries as string interpolation:

## Usage
First we need to mark a [CqlSession](https://docs.datastax.com/en/drivers/java/latest/com/datastax/oss/driver/api/core/CqlSession.html) implicit:

```scala mdoc:silent
import net.nmoncho.helenus._

implicit val session: CqlSession = cqlSession
```

## Queries as Interpolated Strings
Then we can define queries as Interpolated Strings, using the `cql` prefix:

```scala mdoc
val hotel = "Rotterdam Marriott"

val hotelsByName = cql"SELECT * FROM hotels_cql WHERE name = $hotel"

val resultSet = hotelsByName.execute()

val result = resultSet.nextOption()
```

After we interpolate at statement, we'll receive a `ScalaBoundStatement`, which
we cna execute when we see fit.

Interpolated values will be replaced with Named Bind Parameters, making sure the query has
been sanitized.


### Avoiding Boilerplate

To avoid boilerplate, it's also possible to use constants, defined with `final val`, in your queries:

```scala mdoc
object Keyspace {
  final val table = "hotels_cql"

  final val country = "country"
  final val name = "name"
}

val hotelsByNameWithConstants =
  cql"SELECT ${Keyspace.country}, ${Keyspace.name} FROM ${Keyspace.table} WHERE ${Keyspace.name} = $hotel".execute().nextOption()
```

**Note**: Constants will be interpolated _as is_, even if they are in bind parameter position.
This means that depending on the value of your constant, you may have to wrap it in quotes.


## Asynchronous Execution

We can also define interpolated queries asynchronously with the `cqlAsync` prefix:

```scala mdoc
val asyncBoundStatement = cqlAsync"SELECT * FROM hotels_async WHERE name = $hotel"

val asyncResult = for {
  query <- asyncBoundStatement
  resultSet <- query.executeAsync()
} yield resultSet.currPage.nextOption()
```


## Iterating and Extracting Results

Defining and executing queries is one part of the story. The other part is how we make sense
of the [`Row`](https://docs.datastax.com/en/drivers/java/latest/com/datastax/oss/driver/api/core/cql/Row.html)s
we get out of these queries.

We can [iterate](Iterating-Results) results using some extension methods, and we can map
rows to a more meaningful [result](Extracting-Results) using `RowMapper`s.

