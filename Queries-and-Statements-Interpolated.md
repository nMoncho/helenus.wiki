Helenus doesn't want to introduce a complex API to interact with Cassandra. We believe
the best way to do this is by using CQL, and not introduce another layer of abstraction there.

With this in mind, let's see how we can query Cassandra.


## Usage
First we need to mark a [CqlSession](https://docs.datastax.com/en/drivers/java/latest/com/datastax/oss/driver/api/core/CqlSession.html) implicit:

```scala
import net.nmoncho.helenus._

implicit val session: CqlSession = cqlSession
```

## Queries as Interpolated Strings
Just like Scala, Helenus allows you to define queries as Interpolated Strings:

```scala
val hotel = "Rotterdam Marriott"
// hotel: String = "Rotterdam Marriott"

val hotelsByName = cql"SELECT * FROM hotels_cql WHERE name = $hotel"
// hotelsByName: api.cql.WrappedBoundStatement[Row] = net.nmoncho.helenus.api.cql.WrappedBoundStatement@3fb7ab95

val resultSet = hotelsByName.execute()
// resultSet: PagingIterable[Row] = com.datastax.oss.driver.internal.core.PagingIterableWrapper@388c6826

val result = resultSet.nextOption()
// result: Option[Row] = Some(
//   value = com.datastax.oss.driver.internal.core.cql.DefaultRow@5be593e6
// )
```

Interpolated values will be replaced with Named Bind Parameters, making sure the query has
been sanitized.

To avoid boilerplate, it's also possible to use constants, defined with `final val`, in your queries:

```scala
object Keyspace {
  final val table = "hotels_cql"

  final val country = "country"
  final val name = "name"
}

val hotelsByNameWithConstants =
  cql"SELECT ${Keyspace.country}, ${Keyspace.name} FROM ${Keyspace.table} WHERE ${Keyspace.name} = $hotel".execute().nextOption()
// hotelsByNameWithConstants: Option[Row] = Some(
//   value = com.datastax.oss.driver.internal.core.cql.DefaultRow@6cf2f38a
// )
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

```scala
val countryHotel = cql"SELECT * FROM hotels_cql WHERE name = $hotel".as[String]
// countryHotel: api.cql.WrappedBoundStatement[String] = net.nmoncho.helenus.api.cql.WrappedBoundStatement@2c9173d3

countryHotel.execute().nextOption()
// res3: Option[String] = Some(value = "Rotterdam Marriott")
```

### Multiple Columns Query with Tuple Result
When we select multiple columns of the queried table, and we want each row to be a tuple,
we can use the `as` method to specify the type of those tuples:

```scala
val countryAndCapacityHotel = cql"SELECT country, capacity FROM hotels_cql WHERE name = $hotel".as[(String, Int)]
// countryAndCapacityHotel: api.cql.WrappedBoundStatement[(String, Int)] = net.nmoncho.helenus.api.cql.WrappedBoundStatement@383a0683

countryAndCapacityHotel.execute().nextOption()
// res4: Option[(String, Int)] = Some(value = ("NL", 1000))
```

### Case Classes
When we select multiple columns of the queried table, and we want each row to be a instance
of a case class, we can use the `as` method to specify the case class type:

```scala
case class Hotel(name: String, country: String, capacity: Int, occupancy: Int)

implicit val hotelRowMapper: RowMapper[Hotel] = RowMapper[Hotel]
// hotelRowMapper: RowMapper[Hotel] = net.nmoncho.helenus.internal.CaseClassRowMapperDerivation$$anonfun$net$nmoncho$helenus$internal$CaseClassRowMapperDerivation$$$nestedInanonfun$genericCCRowMapperBuilder$1$1@7c0e330d

cql"SELECT * FROM hotels_cql WHERE name = $hotel"
  .as[Hotel]
  .execute()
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
