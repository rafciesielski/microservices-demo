package cart.domain

enum CartError:
  case InvalidQuantity(quantity: Int)
