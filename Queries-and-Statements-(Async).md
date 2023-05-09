The asynchronous API is similar to its _synchronous_ counterpart, for most of it. As 
defined in the DSE Java Driver, we can either `prepareAsync` or `executeAsync`. The
same can be done with Helenus. The difference comes primarily extracting query results.

We build this guide on top of the previous, if you haven't checked that one, please
read the [synchronous counterpart](Queries-and-Statements) of this guide first.


## Usage
First we need to convert a [CqlSession](https://docs.datastax.com/en/drivers/java/latest/com/datastax/oss/driver/api/core/CqlSession.html) using the `toScala` method, and mark the
result implicit:

```scala
import net.nmoncho.helenus._

implicit val session: CqlSession = cqlSession
```

## Queries
Helenus defines several extension methods to create queries:

```scala
val hotelsByName = "SELECT * FROM hotels_async WHERE name = ?".toCQL.prepareAsync[String]
// hotelsByName: concurrent.Future[internal.cql.ScalaPreparedStatement1[String, Row]] = Future(Success(net.nmoncho.helenus.internal.cql.ScalaPreparedStatement1@54157afd))

val result = for {
  query <- hotelsByName
  resultSet <- query.executeAsync("Rotterdam Marriott")
} yield resultSet.currPage.nextOption()
// result: concurrent.Future[Option[Row]] = Future(Success(Some(com.datastax.oss.driver.internal.core.cql.DefaultRow@78b0c740)))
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

```scala
val iterator = for {
  query <- hotelsByName
  resultSet <- query.executeAsync("Rotterdam Marriott")
} yield resultSet.iter(5.second)
// iterator: concurrent.Future[Iterator[Row]] = Future(Success(<iterator>))

iterator.map(_.nextOption())
// res3: concurrent.Future[Option[Row]] = Future(Success(Some(com.datastax.oss.driver.internal.core.cql.DefaultRow@227fc761)))
```

In this example, `iterator` will work like a synchronous iterator, fetching the next
page when it exhaust all values in the current one. The `timeout` parameter is used to
block the call to get the next page.
