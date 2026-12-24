package cart.domain

final case class Cart(items: Map[ProductId, Int]):

  def quantityOf(productId: ProductId): Int =
    items.getOrElse(productId, 0)

  def add(productId: ProductId, quantity: Int): Either[CartError, Cart] =
    if quantity <= 0 then Left(CartError.InvalidQuantity(quantity))
    else
      val total = quantityOf(productId) + quantity
      Right(copy(items = items.updated(productId, total)))

object Cart:
  val empty: Cart = Cart(Map.empty)
