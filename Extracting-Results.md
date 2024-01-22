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

import net.nmoncho.helenus._

implicit val session: CqlSession = cqlSession
```

Defining and executing queries is one part of the story. The other is mapping query
results to Scala types.

Once we can use the `as` method on a `ScalaPreparedStatement` to define what's
the output type for that statement. By default, this type is [`Row`](https://docs.datastax.com/en/drivers/java/latest/com/datastax/oss/driver/api/core/cql/Row.html).

The `as` method requires an implicit `RowMapper` available, but we only need to
define one for complex types, such as case classes, and these can be derived.

There are three scenarios we have to consider:

- Simple types: When we want to query only one column from the table.
- Tuples: When we want to query multiple columns, but we don't want to create a specialized
  record for this (ie. `case class`). _Order is important here_.
- Case Class: When we want to query multiple columns and each row can be mapped to a case class.
  _Order is not important here_.

Only for the last case we have to define an implicit `RowMapper`, in all other cases
Helenus will provide an implicit instance on its own.

### Simple Types

For simple types, we can use the `as` method like this:

```scala mdoc
val countryHotel =
    "SELECT country FROM hotels WHERE name = ?".toCQL
        .prepare[String]
        .as[String]

countryHotel.execute("Rotterdam Marriott").nextOption()
```

### Tuples
For tuples, we can use the `as` method like this:

```scala mdoc
val countryAndCapacityHotel =
    "SELECT country, capacity FROM hotels WHERE name = ?".toCQL
        .prepare[String]
        .as[(String, Int)]

countryAndCapacityHotel.execute("Rotterdam Marriott").nextOption()
```

Notice that the order of the element types tuple in the tuple _must_ match the order of
the select column types.

### Case Classes
For case classes, we need to make an implicit `RowMapper` available, and
then use the `as` method like we have seen before:

```scala mdoc
case class Hotel(name: String, country: String, capacity: Int, occupancy: Int)

implicit val hotelRowMapper: RowMapper[Hotel] = RowMapper[Hotel] // Derive RowMapper

val hotelsByName = "SELECT * FROM hotels WHERE name = ?".toCQL.prepare[String].as[Hotel]

hotelsByName
    .execute("Rotterdam Marriott")
    .nextOption()
```

Notice we use `RowMapper[Hotel]` to derive an instance without too much hassle.

Unlike with Tuples, element type order is not important. With case classes the fields
are mapped by name.
