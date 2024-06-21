
[Pagination](https://docs.datastax.com/en/developer/java-driver/latest/manual/core/paging/)
in Cassandra works a bit differently than with Relational Databases,
any API that wants to provide pagination must account for this.

In a relational database a paginated query would use `LIMIT` and `OFFSET` to
control which page we're fetching, something like this:

```sql
-- Get first 10 element page
SELECT * FROM USERS
LIMIT 10

-- Get second 10 element page
SELECT * FROM USERS
LIMIT 10 OFFSET 10
```

In Cassandra we can specify a _limit_, that is, how big the page is. We cannot
specify an _offset_ from where to continue our pagination, unfortunately.


## Iterating Results

Whether we execute a `PreparedStatement` synchronously or asynchronously, Cassandra
always paginates results through different network requests. This is more evident
in its asynchronous API.

Please see [Iterating Results](Iterating Results)


## Pager

If we want to paginate over the results of a query we can use a `Pager`, which
can be constructed from a `ScalaPreparedStatement`:

```scala
val query = "SELECT * FROM hotels_by_country WHERE country = ?".toCQL.prepare[String].as[Hotel]
// query: internal.cql.ScalaPreparedStatement1[String, Hotel] = net.nmoncho.helenus.internal.cql.ScalaPreparedStatement1@1d91137e

val pager = query.pager("NL")
// pager: api.cql.Pager[Hotel] = net.nmoncho.helenus.internal.cql.Pager@10e1e893

val (nextPager, firstPage) = pager.execute(pageSize = 2)
// nextPager: api.cql.Pager[Hotel] = net.nmoncho.helenus.internal.cql.Pager@4c8694a8
// firstPage: Iterator[Hotel] = non-empty iterator

val (finalPager, secondPage) = pager.execute(pageSize = 10)
// finalPager: api.cql.Pager[Hotel] = net.nmoncho.helenus.internal.cql.Pager@6fd7b502
// secondPage: Iterator[Hotel] = non-empty iterator
```

- A `Pager` is created from a `ScalaPrepareStatement` by providing the query
  parameters we want that query to run with. The statement won't be executed yet,
  but we must provide the parameters up front (more on this below).
- To obtain a page, we can call one of the execution methods on the `Pager`. These
  methods take how many results we want for that page
- The result we get from this execution is the query results as an `Iterator` and
  the `Pager` we can use to get the next page.


### Continuing Paging Execution

Cassandra relies on a [`PagingState`](https://docs.datastax.com/en/drivers/java/latest/com/datastax/oss/driver/api/core/cql/PagingState.html)
to resume execution at a later time. We can save these `PagingState`s and create
a `Pager` with it to resume execution

```scala
val Some(pagingState) = nextPager.pagingState
// pagingState: com.datastax.oss.driver.api.core.cql.PagingState = 001e001000120010526f7474657264616d2048696c746f6ef07ffffffdf07ffffffd0bacc121391f44d2e77b5d0e6d99d4d60004

val Success(continuedPager) = query.pager(pagingState, "NL")
// continuedPager: api.cql.Pager[Hotel] = net.nmoncho.helenus.internal.cql.Pager@70ed7d1b

val (_, secondPageAgain) = continuedPager.execute(pageSize = 10)
// secondPageAgain: Iterator[Hotel] = non-empty iterator
```


### Serializing `PagingState`

Imagine a user is paging over the Hotels available in Rotterdam. A Stateless
Web App would require a way to send and receive a `PagingState` so paging
can be resumed.

We can do this with a `PagerSerializer` which takes care of serializing and
deserializing a `PagingState`:

```scala
import net.nmoncho.helenus.api.cql.PagerSerializer

implicit val serializer: PagerSerializer[String] = PagerSerializer.DefaultPagingStateSerializer
// serializer: PagerSerializer[String] = net.nmoncho.helenus.api.cql.PagerSerializer$DefaultPagingStateSerializer$@836847a

val Some(encodedState) = nextPager.encodePagingState
// encodedState: serializer.SerializedState = "001e001000120010526f7474657264616d2048696c746f6ef07ffffffdf07ffffffd0bacc121391f44d2e77b5d0e6d99d4d60004"

val Success(anotherContinuedPager) = query.pager(encodedState, "NL")
// anotherContinuedPager: api.cql.Pager[Hotel] = net.nmoncho.helenus.internal.cql.Pager@30d8a049

val (_, secondPageAnotherTime) = anotherContinuedPager.execute(pageSize = 10)
// secondPageAnotherTime: Iterator[Hotel] = non-empty iterator
```

We can plug our own implementation if we want to perform a more sophisticated
serialization.


### Why do we have to provide query parameters at construction?

Helenus API requires users to specify which query parameters will be used before
we actually execute the query. While this seems like a limitation, it's actually
a way to prevent errors from happening.

By Cassandra's design:

> The paging state can only be reused with the exact same statement (same query
> string, same parameters). It is an opaque value that is only meant to be collected,
> stored and re-used. If you try to modify its contents or reuse it with a different
> statement, the results are unpredictable.

This means that all three: Query, Parameters, and PagingState are strongly tied
together.

Ideally we would be able to provide a single `Pager` that allows query different
pages using different query parameters from a single query. Instead we must define
an API that doesn't let users alter what query parameters were initially provided.
