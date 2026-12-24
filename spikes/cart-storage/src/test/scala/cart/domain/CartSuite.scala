package cart.domain

import munit.FunSuite

class CartSuite extends FunSuite:

  private val product = ProductId("P1")

  test("adding the same product increases its quantity"):
    val quantity = for
      first <- Cart.empty.add(product, 2)
      second <- first.add(product, 3)
    yield second.quantityOf(product)

    assertEquals(quantity, Right(5))

  test("adding zero units is rejected"):
    assertEquals(Cart.empty.add(product, 0), Left(CartError.InvalidQuantity(0)))

  test("adding a negative quantity is rejected even when the total would stay positive"):
    val result = Cart.empty.add(product, 2).flatMap(_.add(product, -1))

    assertEquals(result, Left(CartError.InvalidQuantity(-1)))
