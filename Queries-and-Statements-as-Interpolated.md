
Let's see how we can define queries as string interpolation:

## Usage
First we need to mark a [CqlSession](https://docs.datastax.com/en/drivers/java/latest/com/datastax/oss/driver/api/core/CqlSession.html) implicit:

```scala
import net.nmoncho.helenus._

implicit val session: CqlSession = cqlSession
```

## Queries as Interpolated Strings
Then we can define queries as Interpolated Strings, using the `cql` prefix:

```scala
val hotel = "Rotterdam Marriott"
// hotel: String = "Rotterdam Marriott"

val hotelsByName = cql"SELECT * FROM hotels_cql WHERE name = $hotel"
// hotelsByName: api.cql.WrappedBoundStatement[Row] = net.nmoncho.helenus.api.cql.WrappedBoundStatement@2026d7df

val resultSet = hotelsByName.execute()
// resultSet: PagingIterable[Row] = com.datastax.oss.driver.internal.core.PagingIterableWrapper@420bcd83

val result = resultSet.nextOption()
// result: Option[Row] = Some(
//   value = com.datastax.oss.driver.internal.core.cql.DefaultRow@4289476e
// )
```

After we interpolate at statement, we'll receive a `ScalaBoundStatement`, which
we cna execute when we see fit.

Interpolated values will be replaced with Named Bind Parameters, making sure the query has
been sanitized.


### Avoiding Boilerplate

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
//   value = com.datastax.oss.driver.internal.core.cql.DefaultRow@61d46998
// )
```

**Note**: Constants will be interpolated _as is_, even if they are in bind parameter position.
This means that depending on the value of your constant, you may have to wrap it in quotes.


## Asynchronous Execution

We can also define interpolated queries asynchronously with the `cqlAsync` prefix:

```scala
val asyncBoundStatement = cqlAsync"SELECT * FROM hotels_async WHERE name = $hotel"
// asyncBoundStatement: concurrent.Future[api.cql.WrappedBoundStatement[Row]] = Future(Failure(com.datastax.oss.driver.api.core.servererrors.InvalidQueryException: unconfigured table hotels_async))

val asyncResult = for {
  query <- asyncBoundStatement
  resultSet <- query.executeAsync()
} yield resultSet.currPage.nextOption()
// asyncResult: concurrent.Future[Option[Row]] = Future(Failure(com.datastax.oss.driver.api.core.servererrors.InvalidQueryException: unconfigured table hotels_async))
```


## Iterating and Extracting Results

Defining and executing queries is one part of the story. The other part is how we make sense
of the [`Row`](https://docs.datastax.com/en/drivers/java/latest/com/datastax/oss/driver/api/core/cql/Row.html)s
we get out of these queries.

We can [iterate](Iterating-Results) results using some extension methods, and we can map
rows to a more meaningful [result](Extracting-Results) using `RowMapper`s.

