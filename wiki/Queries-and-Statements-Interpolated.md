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

## Usage
First we need to mark a [CqlSession](https://docs.datastax.com/en/drivers/java/latest/com/datastax/oss/driver/api/core/CqlSession.html) implicit:

```scala mdoc:silent
import net.nmoncho.helenus._

implicit val session: CqlSession = cqlSession
```

## Queries as Interpolated Strings
Just like Scala, Helenus allows you to define queries as Interpolated Strings:

```scala mdoc
val hotel = "Rotterdam Marriott"

val hotelsByName = cql"SELECT * FROM hotels_cql WHERE name = $hotel"

val resultSet = hotelsByName.execute()

val result = resultSet.nextOption()
```

Interpolated values will be replaced with Named Bind Parameters, making sure the query has
been sanitized.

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

**Note**: Constants will be interpolated as is, even if they are in bind parameter position.
This means that depending on the value of your constant, you may have to wrap it in quotes.

## Extracting Results
Defining and executing queries is one part of the story. The other is mapping query
results to Scala types. With Helenus, we rely on an implicit `RowMapper` to map these
results:

- One column query
- Multiple columns query with rows as tuples: When we want to query multiple columns,
  but we don't want to create a specialized record for this (ie. `case class`).
- Multiple columns query with rows as case classes: When we want to query multiple columns,
  and we have a specialized record.

### One Column Query
When we select only one column of the queried table, we can use the `as` method to specify the
type of the selected column:

```scala mdoc
val countryHotel = cql"SELECT * FROM hotels_cql WHERE name = $hotel".as[String]

countryHotel.execute().nextOption()
```

### Multiple Columns Query with Tuple Result
When we select multiple columns of the queried table, and we want each row to be a tuple,
we can use the `as` method to specify the type of those tuples:

```scala mdoc
val countryAndCapacityHotel = cql"SELECT country, capacity FROM hotels_cql WHERE name = $hotel".as[(String, Int)]

countryAndCapacityHotel.execute().nextOption()
```

### Case Classes
When we select multiple columns of the queried table, and we want each row to be a instance
of a case class, we can use the `as` method to specify the case class type:

```scala mdoc
case class Hotel(name: String, country: String, capacity: Int, occupancy: Int)

implicit val hotelRowMapper: RowMapper[Hotel] = RowMapper[Hotel]

cql"SELECT * FROM hotels_cql WHERE name = $hotel"
  .as[Hotel]
  .execute()
  .nextOption()
```
