import cats.effect.IO
import munit.CatsEffectSuite

class EnvironmentSuite extends CatsEffectSuite:

  test("Cats Effect works"):
    IO.pure(42).map(result => assertEquals(result, 42))
