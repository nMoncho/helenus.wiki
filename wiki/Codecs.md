Cassandra [TypeCodec](https://docs.datastax.com/en/drivers/java/latest/com/datastax/oss/driver/api/core/type/codec/TypeCodec.html) defines how CQL types are mapped to Java types. 
Helenus offers implementations for Scala types without any kind of conversion, such as boxing.

```scala mdoc:invisible
import com.datastax.oss.driver.api.core.CqlSession
import com.datastax.oss.driver.api.core.`type`.codec.TypeCodec
import net.nmoncho.helenus.docs.WikiHelper

val cqlSession: CqlSession = WikiHelper.cqlSession

WikiHelper.executeDDL(
    """CREATE TYPE address(
        |  street      TEXT,
        |  number      INT,
        |  addition    TEXT
        |)""".stripMargin
)
```

## Usage
These `TypeCodec` implementations are meant to be used as transparently as possible. In order to make them available, just import:

```scala mdoc
import net.nmoncho.helenus._
```

This will make them implicitly available. Please make any new `TypeCodec` implicit, so it can be
picked up by Helenus.

## Supported Codecs

Helenus supports the following types:

- [Java Types](#java-types-and-dse-types): `String`, `UUID`, `Instant`, `LocalDate`, `LocalTime`, `InetAddress`.
- [`AnyVal`](#anyval-types) types: `Boolean`, `Byte`, `Double`, `Float`, `Int`, `Long`, `Short`.
  - This means, if used properly, no more boxing.
- [Collections](#collections): `Seq`, `List`, `Vector`, `Map`, `Set`, `SortedMap`, `SortedSet`. There are also some _mutable_ alternatives.
- [Tuples](#tuples): Encoded as regular Cassandra tuples
- [Enumerations](#enumerations): Can be encoded by name or by order.
- [User Defined Types](#user-defined-types-udts): Encoded as regular Cassandra UDTs
- [DSE Types](#java-types-and-dse-types): `Point`, `LineString`, `Polygon`, and `DateRange`.
- Others: `Option`, and `Either` (encoded as a tuple).


### Java Types and DSE Types
We leverage the codecs defined in [TypeCodecs](https://docs.datastax.com/en/drivers/java/latest/com/datastax/oss/driver/api/core/type/codec/TypeCodecs.html), and in [DseTypeCodecs](https://docs.datastax.com/en/drivers/java/latest/com/datastax/dse/driver/api/core/type/codec/DseTypeCodecs.html).

### `AnyVal` Types
We implement codecs for each one of these types to avoid boxing, and ensure performance.

### Collections
We implement codecs for collection types to avoid conversions (e.g like the conversions available in `scala.jdk.CollectionConverters`)

#### Where is the `TypeCodec` for _X_ Collection?
We don't provide `TypeCodec`s for all collections, just for some traits and some implementations.
If you need support for another collection, you can extend one of the three abstract classes: `AbstractSeqCodec`, `AbstractSetCodec`, or `AbstractMapCodec`.

For example, say you'd like to `ArraySeq`, you could implement it by doing:

```scala mdoc:invisible
import net.nmoncho.helenus.internal.codec.collection._
import com.datastax.oss.driver.api.core.`type`.codec.TypeCodec
import com.datastax.oss.driver.api.core.`type`.reflect.GenericType
import com.datastax.oss.driver.api.core.`type`.reflect.GenericTypeParameter
import com.datastax.oss.driver.shaded.guava.common.reflect.TypeToken
```
```scala mdoc:silent
class IndexedSeqCodec[T](inner: TypeCodec[T], frozen: Boolean)
    extends AbstractSeqCodec[T, IndexedSeq](inner, frozen) {

    override val getJavaType: GenericType[IndexedSeq[T]] =
        GenericType
        .of(new TypeToken[IndexedSeq[T]]() {}.getType)
        .where(new GenericTypeParameter[T] {}, inner.getJavaType.wrap())
        .asInstanceOf[GenericType[IndexedSeq[T]]]

    override def toString: String = s"IndexedSeqCodec[${inner.getCqlType.toString}]"
}

implicit def indexedSeqOf[T](implicit inner: TypeCodec[T]): TypeCodec[IndexedSeq[T]] =
    new IndexedSeqCodec(inner, frozen = true)
```

Please remember to create an implicit instance so Helenus can pick up on it.

##### And What About _Mutable_ Collections?

Just like immutable collections, Helenus provides `TypeCodec`s for some implementations,
like `Buffer`, or `mutable.IndexedSeq`. If you need support for another collection, you
can implement one yourself, it's pretty easy and straightforward.

Let's take `Buffer` as an example:

```scala mdoc:silent
import scala.collection.mutable

class BufferCodec[T](inner: TypeCodec[T], frozen: Boolean)
    extends AbstractSeqCodec[T, mutable.Buffer](inner, frozen) {

    override val getJavaType: GenericType[mutable.Buffer[T]] =
        GenericType
        .of(new TypeToken[mutable.Buffer[T]]() {}.getType)
        .where(new GenericTypeParameter[T] {}, inner.getJavaType.wrap())
        .asInstanceOf[GenericType[mutable.Buffer[T]]]

}
```

1. Create a class for the collection you want a `TypeCodec` for. This 
   class must take as parameter:
   1. The `TypeCodec` of its elements
   2. Whether this codec is used on a Frozen Collection
2. Extend one of the Collection `TypeCodec`. In this case we're using
   `AbstractSeqCodec`. Notice we have use `T` (ie. the collection element
   type), and `mutablecoll.Buffer` as type parameters. This will let the parent
   class know what's the expected collection type.
3. Override `getJavaType`, which should return a `GenericType` of the expected
   collection type, in this case `Buffer[T]`. A `GenericType` can be created as
   follows
   1. Use the `GenericType.of` method, while supplying a `TypeToken` of the
      expected collection type.
   2. Use the `where` method to specify any type parameters the collection will
      use. `Buffer` in this case only uses one type parameter, whereas `Map` would
      call `where` twice, one for the key type parameter and another for the value.


### Tuples
Helenus allows you to work natively with Scala tuples. These are mapped one-to-one to Casandra [Tuple type](https://docs.datastax.com/en/cql-oss/3.3/cql/cql_reference/tupleType.html). There
is no need for defining or using [TupleType](https://docs.datastax.com/en/drivers/java/latest/com/datastax/oss/driver/api/core/type/TupleType.html) or [TupleValue](https://docs.datastax.com/en/drivers/java/latest/com/datastax/oss/driver/api/core/data/TupleValue.html).

As long as the necessary `import` is used, `TypeCodec`s for tuples are implicitly derived with [Shapeless](https://github.com/milessabin/shapeless).

### Enumerations
[Enumerations](https://www.scala-lang.org/api/2.13.x/scala/Enumeration.html) can be encoded either by name, or by order, mapping the enumeration to a column of type `TEXT`, or `INT` respectively.

Mark your enumeration either with the `NominalEncoded` or the `OrdinalEncoded` annotation:

```scala mdoc
import net.nmoncho.helenus.api.{ NominalEncoded, OrdinalEncoded }

@NominalEncoded
object Fingers extends Enumeration {
 type Finger = Value

 val Thumb, Index, Middle, Ring, Little = Value
}

@OrdinalEncoded
object Planets extends Enumeration {
 type Planet = Value

 val Mercury, Venus, Earth, Mars, Jupiter, Saturn, Uranus, Neptune = Value
}

val fingerCodec: TypeCodec[Fingers.Finger] = Codec[Fingers.Finger]
val planetCodec: TypeCodec[Planets.Planet] = Codec[Planets.Planet]
```

#### Enumerations without extending `Enumeration`
We can use a `sealed trait` or a `sealed abstract class` as an idiom to define an enumeration.
We can define a `TypeCodec` for them with a [MappingCodec](https://docs.datastax.com/en/drivers/java/latest/com/datastax/oss/driver/api/core/type/codec/MappingCodec.html):

```scala mdoc
sealed abstract class Room(val name: String)
object Room {
    case object LivingRoom extends Room("living-room")
    case object Bathroom extends Room("bathroom")
    case object Bedroom extends Room("bedroom")

    def apply(str: String): Room = str match {
        case "living-room" => LivingRoom
        case "bathroom" => Bathroom
        case "bedroom" => Bedroom
    }

    implicit val roomCodec: TypeCodec[Room] =
        Codec.mappingCodec[String, Room](Room.apply, _.name)
}
```

### User Defined Types (UDTs)
Cassandra [UDTs](https://docs.datastax.com/en/cql-oss/3.3/cql/cql_reference/cqlRefUDType.html) can
be mapped to _case classes_. By using the `udtOf` we can derive a `TypeCodec`:

```scala mdoc
case class Address(street: String, number: Int, addition: String)

implicit val addressCodec: TypeCodec[Address] = Codec.udtOf[Address]()
```

This method takes three optional parameters:

- `keyspace`: In which keyspace is the CQL type defined. If left blank, the session's keyspace will be used.
- `name`: CQL Type's Name. If left blank, the `case class` SimpleClassName will be used (considering the column mapper)
- `frozen`: Where the CQL type is frozen or not. This is `true` by default.


#### UDT Field Order

When using `udtOf` it's important to respect the same component order as the one used in
the CQL type. For the previous example, this would be a valid definition:

```cql
CREATE TYPE address(
    street      TEXT,
    number      INT,
    addition    TEXT
);
```

If you cannot respect this restriction, please use `udtFrom`:

```scala mdoc
case class Addr(street: String, addition: String, number: Int)

implicit val addrCodec: TypeCodec[Addr] = Codec.udtFrom[Addr](session = cqlSession, name = "address")
```

Notice that this method requires a [CqlSession](https://docs.datastax.com/en/drivers/java/latest/com/datastax/oss/driver/api/core/CqlSession.html) that will be used to find how
the fields should be mapped. Also, when tagging the case class, we specify in which
_keyspace_ is defined, and with what _name_.

This method takes three optional parameters:

- `keyspace`: In which keyspace is the CQL type defined. If left blank, the session's keyspace will be used.
- `name`: CQL Type's Name. If left blank, the `case class` SimpleClassName will be used (considering the column mapper)
- `frozen`: Where the CQL type is frozen or not. This is `true` by default.
