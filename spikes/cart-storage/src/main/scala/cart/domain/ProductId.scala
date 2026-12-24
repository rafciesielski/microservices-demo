package cart.domain

opaque type ProductId = String

object ProductId:
  def apply(value: String): ProductId = value