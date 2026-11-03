
Helenus provides a type-safe DSL built around a table described as a case class. The case class is
the single source of truth: DDL and full-row projections derive every column from its fields.
A mismatch between the case class and the declared columns will fail to compile.

The DSL also enforces at compile time what CQL enforces at runtime, so mistakes such as an `INSERT`
without its whole primary key, or a query that would need `ALLOW FILTERING`, are caught before you
reach the database.

## Installation
Include the library into you project definition (currently published for Scala 2.13 only):

```scala
libraryDependencies += "net.nmoncho" %% "helenus-tables" % "2.0.0"
```

## Setup
The DSL is imported from `net.nmoncho.helenus.tables`, alongside the core library. Marking your session
implicit is the only other thing required:

```scala
import java.time.Duration
import java.util.UUID

import net.nmoncho.helenus._
import net.nmoncho.helenus.tables._

implicit val session: CqlSession = cqlSession
```

The full set of public types lives under `net.nmoncho.helenus.api.tables`.

## Defining a Table
A table is a definition extending `Table`, with the case class it maps to, its keyspace, and its name:

```scala
case class User(id: UUID, username: String, age: Int, email: String)

object UsersTable extends Table[User]("helenus_wiki", "tables_users") {
  // Don't set explicit types on columns to keep full column tagging
  val id       = column[UUID]("id")
  val username = column[String]("username")
  val age      = column[Int]("age")
  val email    = column[String]("email")

  // Adding a field to `User` without a matching column fails to compile here
  protected val columns = registerAllColumns(id :: username :: age :: email :: HNil)

  // Type-level key declarations drive the DDL and the compile-time query gates
  type PK = id.Tag :: HNil
  type CK = username.Tag :: HNil
}
```

Each column name must match a field of the case class, with the type stated as a type argument. An
ascription such as `val id: Column[UUID]` widens away the column's tag, and breaks the `PK` and `CK`
declarations.

### Composite Keys, Clustering Order, and Naming
List several columns in `PK` to get a composite partition key. Clustering columns are ascending by
default, and can be wrapped with `.Desc` (or `.Asc`). Column names are derived from field names, which you
can change by overriding `naming` with a [ColumnNamingScheme](Home#concepts):

```scala
case class SensorReading(deviceId: UUID, year: Int, ts: Long, reading: Double)

object SensorReadingsTable extends Table[SensorReading]("helenus_wiki", "tables_sensor_readings") {
  override protected def naming: ColumnNamingScheme = ColumnNamingScheme.SnakeCase

  val deviceId = column[UUID]("deviceId")
  val year     = column[Int]("year")
  val ts       = column[Long]("ts")
  val reading  = column[Double]("reading")

  protected val columns = registerAllColumns(deviceId :: year :: ts :: reading :: HNil)

  type PK = deviceId.Tag :: HNil
  type CK = year.Tag :: ts.Desc :: HNil
}
```

### Frozen Columns
A frozen collection is mapped with a `Frozen` field, and declared with `frozenColumn`:

```scala
import net.nmoncho.helenus.api.tables.Frozen

case class Snapshot(id: UUID, labels: Frozen[Set[String]])

object SnapshotsTable extends Table[Snapshot]("helenus_wiki", "tables_snapshots") {
  val id     = column[UUID]("id")
  val labels = frozenColumn[Set[String]]("labels")

  protected val columns = registerAllColumns(id :: labels :: HNil)

  type PK = id.Tag :: HNil
  type CK = HNil
}
```

A frozen collection is a single value, so it only supports whole-value equality. Operations such as
`contains` don't compile on it.

### Static Columns
A static column holds a single value, shared by every row of a partition. The table must have at least
one clustering column, and a static column can't be part of the primary key:

```scala
case class Transaction(accountId: UUID, txId: UUID, accountName: String, amount: Double)

object TransactionsTable extends Table[Transaction]("helenus_wiki", "tables_transactions") {
  override protected def naming: ColumnNamingScheme = ColumnNamingScheme.SnakeCase

  val accountId   = column[UUID]("accountId")
  val txId        = column[UUID]("txId")
  val accountName = staticColumn[String]("accountName")
  val amount      = column[Double]("amount")

  protected val columns = registerAllColumns(accountId :: txId :: accountName :: amount :: HNil)

  type PK = accountId.Tag :: HNil
  type CK = txId.Tag :: HNil
}
```

### Computed Columns
A computed column is stored in the table, but its value is derived from the case class instead of being
one of its fields. It isn't registered with `registerAllColumns`, and the `RowMapper` skips it, but it's 
part of the DDL and of `insertFrom`, and it can be used in keys and predicates:

```scala
case class Metric(id: UUID, name: String, value: Double)

object MetricsTable extends Table[Metric]("helenus_wiki", "tables_metrics") {
  val id    = column[UUID]("id")
  val name  = column[String]("name")
  val value = column[Double]("value")
  val shard = computedColumn("shard")(_.name.length)

  protected val columns = registerAllColumns(id :: name :: value :: HNil)

  type PK = shard.Tag :: id.Tag :: HNil
  type CK = name.Tag :: HNil
}
```

## Creating Tables
The method `create` derives the `CREATE TABLE` statement from the definition.
Use `toCQL` to inspect a statement, and `execute` to run it:

```scala
UsersTable.create.ifNotExists.toCQL
// res0: String = "CREATE TABLE IF NOT EXISTS helenus_wiki.tables_users (id uuid, username text, age int, email text, PRIMARY KEY (id, username))"

SensorReadingsTable.create.ifNotExists.toCQL
// res1: String = "CREATE TABLE IF NOT EXISTS helenus_wiki.tables_sensor_readings (device_id uuid, year int, ts bigint, reading double, PRIMARY KEY (device_id, year, ts)) WITH CLUSTERING ORDER BY (year ASC, ts DESC)"

SnapshotsTable.create.ifNotExists.toCQL
// res2: String = "CREATE TABLE IF NOT EXISTS helenus_wiki.tables_snapshots (id uuid, labels frozen<set<text>>, PRIMARY KEY (id))"

TransactionsTable.create.ifNotExists.toCQL
// res3: String = "CREATE TABLE IF NOT EXISTS helenus_wiki.tables_transactions (account_id uuid, tx_id uuid, account_name text STATIC, amount double, PRIMARY KEY (account_id, tx_id))"

MetricsTable.create.ifNotExists.toCQL
// res4: String = "CREATE TABLE IF NOT EXISTS helenus_wiki.tables_metrics (id uuid, name text, value double, shard int, PRIMARY KEY ((shard, id), name))"
```

```scala
UsersTable.create.ifNotExists.execute()
SensorReadingsTable.create.ifNotExists.execute()
SnapshotsTable.create.ifNotExists.execute()
TransactionsTable.create.ifNotExists.execute()
MetricsTable.create.ifNotExists.execute()
```

### Table Options
Table options are available through `with*` methods. They are rendered in the `WITH` clause, next to the
clustering order:

```scala
import net.nmoncho.helenus.api.tables.ddl.TableOptions

SensorReadingsTable.create
  .withComment("Readings per device")
  .withGcGraceSeconds(Duration.ofDays(1))
  .withCompaction(TableOptions.CompactionStrategy.LeveledCompactionStrategy())
  .toCQL
// res10: String = "CREATE TABLE helenus_wiki.tables_sensor_readings (device_id uuid, year int, ts bigint, reading double, PRIMARY KEY (device_id, year, ts)) WITH CLUSTERING ORDER BY (year ASC, ts DESC) AND comment = 'Readings per device' AND gc_grace_seconds = 86400 AND compaction = {'class': 'LeveledCompactionStrategy'}"
```

Use `withOption` for an option without a dedicated method. Its value is rendered verbatim, so never build 
it from untrusted input.

### Dropping and Truncating Tables

```scala
UsersTable.truncate.toCQL
// res11: String = "TRUNCATE TABLE helenus_wiki.tables_users"

UsersTable.drop.ifExists.toCQL
// res12: String = "DROP TABLE IF EXISTS helenus_wiki.tables_users"
```

## Indices
Wrap a column with `index` to declare a secondary index on it. This does two things: it registers the
statements returned by `createIndexes`, and it lets queries use that column without `allowFiltering`:

```scala
case class Article(id: UUID, title: String, tags: Set[String], categories: Set[String])

object ArticlesTable extends Table[Article]("helenus_wiki", "tables_articles") {
  val id         = column[UUID]("id")
  val title      = column[String]("title")
  val tags       = index(column[Set[String]]("tags"))
  val categories = column[Set[String]]("categories")

  protected val columns = registerAllColumns(id :: title :: tags :: categories :: HNil)

  type PK = id.Tag :: HNil
  type CK = HNil
}
```

The method `create` doesn't create the indices, so they need to be created after the table:

```scala
ArticlesTable.createIndexes.map(_.ifNotExists.toCQL)
// res13: Seq[String] = List(
//   "CREATE INDEX IF NOT EXISTS tables_articles_tags_idx ON helenus_wiki.tables_articles (tags)"
// )
```

```scala
ArticlesTable.create.ifNotExists.execute()
ArticlesTable.createIndexes.foreach(index => session.execute(index.ifNotExists.toCQL))

val articleId = UUID.fromString("7f0c1a52-3b1e-4c8a-9d57-2f6b8e1c4a90")

ArticlesTable
  .insertFrom(Article(articleId, "Type-safe CQL", Set("scala"), Set("backend")))
  .execute()
```

With the index in place, `contains` on `tags` runs as is, whereas `contains` on `categories` has to opt in
to filtering:

```scala
ArticlesTable.select()
  .where(ArticlesTable.tags.contains("scala"))
  .execute()
  .nextOption()
// res17: Option[Article] = Some(
//   value = Article(
//     id = 7f0c1a52-3b1e-4c8a-9d57-2f6b8e1c4a90,
//     title = "Type-safe CQL",
//     tags = Set("scala"),
//     categories = Set("backend")
//   )
// )

ArticlesTable.select()
  .where(ArticlesTable.categories.contains("backend"))
  .allowFiltering
  .execute()
  .nextOption()
// res18: Option[Article] = Some(
//   value = Article(
//     id = 7f0c1a52-3b1e-4c8a-9d57-2f6b8e1c4a90,
//     title = "Type-safe CQL",
//     tags = Set("scala"),
//     categories = Set("backend")
//   )
// )
```

Cassandra allows at most one index-driven restriction without `ALLOW FILTERING`, even alongside a full 
primary key. The DSL doesn't model this limit, so a query combining two of them compiles, but the server 
rejects it unless you use `allowFiltering`.

### Map Indices
`index` on a map column registers three indices: one on its values (for `contains`), one on its keys (for
`containsKey`), and one on its entries (for `entry`). To only create some of them, compose `indexValues`,
`indexKeys`, and `indexEntries`. An operation without a matching index still needs `allowFiltering`:

```scala
case class Profile(id: UUID, attributes: Map[String, String], settings: Map[String, String])

object ProfilesTable extends Table[Profile]("helenus_wiki", "tables_profiles") {
  val id         = column[UUID]("id")
  val attributes = index(column[Map[String, String]]("attributes"))
  val settings   = indexKeys(indexValues(column[Map[String, String]]("settings")))

  protected val columns = registerAllColumns(id :: attributes :: settings :: HNil)

  type PK = id.Tag :: HNil
  type CK = HNil
}
```

```scala
ProfilesTable.createIndexes.map(_.toCQL)
// res19: Seq[String] = List(
//   "CREATE INDEX tables_profiles_attributes_idx ON helenus_wiki.tables_profiles (attributes)",
//   "CREATE INDEX tables_profiles_attributes_keys_idx ON helenus_wiki.tables_profiles (KEYS(attributes))",
//   "CREATE INDEX tables_profiles_attributes_entries_idx ON helenus_wiki.tables_profiles (ENTRIES(attributes))",
//   "CREATE INDEX tables_profiles_settings_idx ON helenus_wiki.tables_profiles (settings)",
//   "CREATE INDEX tables_profiles_settings_keys_idx ON helenus_wiki.tables_profiles (KEYS(settings))"
// )

ProfilesTable.select().where(ProfilesTable.attributes.entry("color", "red")).toCQL
// res20: String = "SELECT * FROM helenus_wiki.tables_profiles WHERE attributes['color'] = 'red'"

ProfilesTable.select().where(ProfilesTable.settings.containsKey("locale")).toCQL
// res21: String = "SELECT * FROM helenus_wiki.tables_profiles WHERE settings CONTAINS KEY 'locale'"
```

### Index Names and Custom Indices
Index names are derived from the table and column names, and can be set with `name`. Use `kind` for a 
custom index, such as Storage-Attached Indexing (SAI). `SAI.openSource` is the class for Apache Cassandra 
5.0+, and `SAI.dse` the one for DataStax Enterprise 6.8+:

```scala
import net.nmoncho.helenus.api.tables.ddl.IndexKind
import net.nmoncho.helenus.api.tables.ddl.SAI

case class Author(id: UUID, handle: String, bio: String)

object AuthorsTable extends Table[Author]("helenus_wiki", "tables_authors") {
  val id     = column[UUID]("id")
  val handle = index(column[String]("handle"), name = Some("authors_by_handle"))
  val bio    = index(
    column[String]("bio"),
    kind = IndexKind.Custom(SAI.openSource, Map("case_sensitive" -> "false"))
  )

  protected val columns = registerAllColumns(id :: handle :: bio :: HNil)

  type PK = id.Tag :: HNil
  type CK = HNil
}
```

```scala
AuthorsTable.createIndexes.map(_.toCQL)
// res22: Seq[String] = List(
//   "CREATE INDEX authors_by_handle ON helenus_wiki.tables_authors (handle)",
//   "CREATE CUSTOM INDEX tables_authors_bio_idx ON helenus_wiki.tables_authors (bio) USING 'org.apache.cassandra.index.sai.StorageAttachedIndex' WITH OPTIONS = {'case_sensitive': 'false'}"
// )
```

## Inserting Data
An `INSERT` is built by assigning columns with `:=`. The whole primary key must be set:

```scala
val userId = UUID.fromString("b995a896-4ad8-471a-9b05-4fb6fbc6fdd6")

UsersTable.insert
  .value(UsersTable.id := userId)
  .value(UsersTable.username := "alice")
  .value(UsersTable.age := 30)
  .execute()
```

```scala
// Doesn't compile: the `username` clustering column is missing
UsersTable.insert
  .value(UsersTable.id := userId)
  .value(UsersTable.age := 30)
  .execute()
```

The method `insertFrom` inserts a whole entity at once, including any computed column:

```scala
UsersTable.insertFrom(User(userId, "bob", 25, "bob@example.com")).execute()

MetricsTable.insertFrom(Metric(userId, "cpu", 0.75)).execute()
```

An insert also supports `ifNotExists`, `usingTTL`, and `usingTimestamp`:

```scala
UsersTable.insertFrom(User(userId, "carol", 40, "carol@example.com"))
  .ifNotExists
  .usingTTL(Duration.ofHours(1))
  .toCQL
// res26: String = "INSERT INTO helenus_wiki.tables_users (id, username, age, email) VALUES (b995a896-4ad8-471a-9b05-4fb6fbc6fdd6, 'carol', 40, 'carol@example.com') IF NOT EXISTS USING TTL 3600"
```

## Querying Data
`select()` retrieves the whole row, using the case class as output. Predicates are given in a single 
`where` call, combined with `and`, in any order. Results are returned as a `PagingIterable`:

```scala
UsersTable.select()
  .where(UsersTable.username === "alice" and UsersTable.id === userId)
  .execute()
  .nextOption()
// res27: Option[User] = Some(
//   value = User(
//     id = b995a896-4ad8-471a-9b05-4fb6fbc6fdd6,
//     username = "alice",
//     age = 30,
//     email = null
//   )
// )
```

To retrieve only some columns, name them on `select`. A single column is returned as its type, and several
columns as a tuple:

```scala
UsersTable.select(UsersTable.age)
  .where(UsersTable.id === userId and UsersTable.username === "alice")
  .execute()
  .nextOption()
// res28: Option[Int] = Some(value = 30)

UsersTable.select(UsersTable.username, UsersTable.age)
  .where(UsersTable.id === userId and UsersTable.username === "alice")
  .execute()
  .nextOption()
// res29: Option[(String, Int)] = Some(value = ("alice", 30))
```

### Predicates
The available predicates are `===`, `>`, `>=`, `<`, `<=`, `!==`, `in`, `contains`, `containsKey`, and 
`entry`. Ranges and `in` are only allowed where CQL permits them, following the clustering-column prefix 
rules:

```scala
val deviceId = UUID.fromString("0a4d8f3e-6c21-4e7b-8b1a-5d9e3f7c2a10")
// deviceId: UUID = 0a4d8f3e-6c21-4e7b-8b1a-5d9e3f7c2a10

SensorReadingsTable.select()
  .where(
    SensorReadingsTable.deviceId === deviceId and
      SensorReadingsTable.year === 2026 and
      SensorReadingsTable.ts > 100L and
      SensorReadingsTable.ts <= 200L
  )
  .toCQL
// res30: String = "SELECT * FROM helenus_wiki.tables_sensor_readings WHERE device_id = 0a4d8f3e-6c21-4e7b-8b1a-5d9e3f7c2a10 AND year = 2026 AND ts > 100 AND ts <= 200"

UsersTable.select()
  .where(UsersTable.id === userId and UsersTable.username.in(Seq("alice", "bob")))
  .toCQL
// res31: String = "SELECT * FROM helenus_wiki.tables_users WHERE id = b995a896-4ad8-471a-9b05-4fb6fbc6fdd6 AND username IN ('alice', 'bob')"
```

Skipping a clustering column doesn't compile:

```scala
// Doesn't compile: the `year` clustering column is skipped
SensorReadingsTable.select()
  .where(SensorReadingsTable.deviceId === deviceId and SensorReadingsTable.ts > 100L)
  .execute()
```

### Ordering and Limiting

```scala
SensorReadingsTable.select()
  .where(SensorReadingsTable.deviceId === deviceId)
  .orderBy(SensorReadingsTable.year.asc, SensorReadingsTable.ts.desc)
  .limit(10)
  .toCQL
// res32: String = "SELECT * FROM helenus_wiki.tables_sensor_readings WHERE device_id = 0a4d8f3e-6c21-4e7b-8b1a-5d9e3f7c2a10 ORDER BY year ASC, ts DESC LIMIT 10"
```

### Filtering
A query restricting a non-key column, without a suitable index, doesn't compile:

```scala
// Doesn't compile: `age` isn't part of the primary key
UsersTable.select().where(UsersTable.age > 25).execute()
```

Use `allowFiltering` to opt in explicitly. It has to be the last call before executing the query:

```scala
UsersTable.select(UsersTable.username)
  .where(UsersTable.age > 25)
  .limit(10)
  .allowFiltering
  .toCQL
// res33: String = "SELECT username FROM helenus_wiki.tables_users WHERE age > 25 LIMIT 10 ALLOW FILTERING"
```

## Updating Data
An `UPDATE` requires at least one assignment, and its whole primary key to be restricted.
It also supports `ifExists`, `usingTTL`, and `usingTimestamp`:

```scala
UsersTable.update
  .set(UsersTable.age := 31)
  .set(UsersTable.email := "alice@example.com")
  .where(UsersTable.id === userId and UsersTable.username === "alice")
  .execute()
```

```scala
UsersTable.update
  .usingTTL(Duration.ofHours(2))
  .set(UsersTable.age := 32)
  .where(UsersTable.id === userId and UsersTable.username === "alice")
  .ifExists
  .toCQL
// res35: String = "UPDATE helenus_wiki.tables_users USING TTL 7200 SET age = 32 WHERE id = b995a896-4ad8-471a-9b05-4fb6fbc6fdd6 AND username = 'alice' IF EXISTS"
```

## Deleting Data
A `DELETE` can remove a row, a whole partition, or a clustering range.
It also supports `ifExists` and `usingTimestamp`, but not `in`:

```scala
UsersTable.delete
  .where(UsersTable.id === userId and UsersTable.username === "bob")
  .toCQL
// res36: String = "DELETE FROM helenus_wiki.tables_users WHERE id = b995a896-4ad8-471a-9b05-4fb6fbc6fdd6 AND username = 'bob'"

UsersTable.delete
  .where(UsersTable.id === userId)
  .toCQL
// res37: String = "DELETE FROM helenus_wiki.tables_users WHERE id = b995a896-4ad8-471a-9b05-4fb6fbc6fdd6"

SensorReadingsTable.delete
  .where(
    SensorReadingsTable.deviceId === deviceId and
      SensorReadingsTable.year === 2026 and
      SensorReadingsTable.ts > 100L
  )
  .toCQL
// res38: String = "DELETE FROM helenus_wiki.tables_sensor_readings WHERE device_id = 0a4d8f3e-6c21-4e7b-8b1a-5d9e3f7c2a10 AND year = 2026 AND ts > 100"
```

Use `column` to remove only some columns, which requires the whole primary key:

```scala
UsersTable.delete
  .column(UsersTable.email)
  .where(UsersTable.id === userId and UsersTable.username === "alice")
  .toCQL
// res39: String = "DELETE email FROM helenus_wiki.tables_users WHERE id = b995a896-4ad8-471a-9b05-4fb6fbc6fdd6 AND username = 'alice'"
```

## Batches
`Batch` groups `INSERT`, `UPDATE`, and `DELETE` statements, which can span several tables. Batches are logged
by default. Use `Batch.unlogged` or `Batch.counter` for the other types, and `usingTimestamp` to set a timestamp:

```scala
Batch(
  UsersTable.insert
    .value(UsersTable.id := userId)
    .value(UsersTable.username := "dave")
    .value(UsersTable.age := 22)
).and(
  UsersTable.update
    .set(UsersTable.age := 33)
    .where(UsersTable.id === userId and UsersTable.username === "alice")
).execute()
```

## Prepared Statements
Passing the `?` bind marker instead of a value leaves a hole in the statement. Such a statement can't be run with
`execute`, and has to be prepared with `prepare` (or `prepareAsync`) instead. The result is a
[ScalaPreparedStatement](Queries-and-Statements-as-Functions) taking one argument per marker, in the order they
were written, so it can be used in the same way as any other statement in Helenus:

```scala
val byId = UsersTable.select()
  .where(UsersTable.id === ? and UsersTable.username === ?)
  .prepare
// byId: internal.cql.ScalaPreparedStatement2[UUID, String, User] = net.nmoncho.helenus.api.tables.dml.ToPrepared$$anon$5$$anon$6@30990d62

byId.execute(userId, "alice").nextOption()
// res41: Option[User] = Some(
//   value = User(
//     id = b995a896-4ad8-471a-9b05-4fb6fbc6fdd6,
//     username = "alice",
//     age = 33,
//     email = "alice@example.com"
//   )
// )
```

```scala
val insertUser = UsersTable.insert
  .value(UsersTable.id := ?)
  .value(UsersTable.username := ?)
  .value(UsersTable.age := ?)
  .prepare

insertUser.execute(userId, "erin", 27)
```

Literal values and markers can be mixed. A prepared `Batch` produces a function returning a `BatchStatement`, with
its parameters collected across its statements in writing order:

```scala
val insertAndUpdate = Batch(
  UsersTable.insert
    .value(UsersTable.id := userId)
    .value(UsersTable.username := ?)
    .value(UsersTable.age := 30)
).and(
  SensorReadingsTable.update
    .set(SensorReadingsTable.reading := 1.0)
    .where(
      SensorReadingsTable.deviceId === deviceId and
        SensorReadingsTable.year === ? and
        SensorReadingsTable.ts === 100L
    )
).prepare

session.execute(insertAndUpdate("frank", 2026))
```

## Async Execution
Every statement can also be run with `executeAsync`, which returns a `Future`. An implicit 
`ExecutionContext` is required:

```scala
import scala.concurrent.ExecutionContext.Implicits.global
import scala.concurrent.Future

val asyncInsert: Future[_] = UsersTable
  .insertFrom(User(userId, "grace", 52, "grace@example.com"))
  .executeAsync()

val asyncSelect = UsersTable.select()
  .where(UsersTable.id === userId and UsersTable.username === "alice")
  .executeAsync()
```

## Inspecting Statements
`toCQL` renders a statement with its values inlined as literals. It's meant for inspection, logging, and 
debugging, not for execution, as the escaping of those literals is only as correct as each `TypeCodec`. 
To run a statement use `execute`, `executeAsync`, or `prepare`, which bind values through their codecs.

## Scope
The following are not implemented yet:

- **Collection element operations**: `set(col := value)` replaces the whole column, so there are no element-level
  updates such as appending to a list, adding to or removing from a set or map, or setting a single map entry.
- **Counters**: There is no counter-increment assignment (e.g. `col = col + 1`).
- **LWT column conditions**: Conditional writes are limited to `IF EXISTS` and `IF NOT EXISTS`, so per-column
  conditions (e.g. `IF col = value`) aren't supported.

Until a construct lands in the DSL, you can drop down to the
[`cql"..."` interpolator](Queries-and-Statements-as-Interpolated), which works with the same session and 
codecs.
