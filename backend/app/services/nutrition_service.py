from dataclasses import dataclass


@dataclass
class Nutrition:

    calories: float
    protein: float
    carbohydrates: float
    fat: float
    fiber: float


class NutritionService:

    """
    Nutrition lookup service.

    All nutrition values are per 100 grams.

    These are baseline estimates and should eventually
    be replaced/validated against a more authoritative
    nutrition dataset.
    """

    FOOD_DATABASE = {

        # -----------------------------------------
        # Rice / grains
        # -----------------------------------------

        "rice": {
            "calories": 130.0,
            "protein": 2.7,
            "carbohydrates": 28.0,
            "fat": 0.3,
            "fiber": 0.4
        },

        "fried rice": {
            "calories": 174.0,
            "protein": 4.0,
            "carbohydrates": 28.0,
            "fat": 5.0,
            "fiber": 1.2
        },

        "biryani": {
            "calories": 180.0,
            "protein": 5.0,
            "carbohydrates": 28.0,
            "fat": 5.0,
            "fiber": 1.5
        },

        "pulao": {
            "calories": 170.0,
            "protein": 4.0,
            "carbohydrates": 27.0,
            "fat": 5.0,
            "fiber": 1.5
        },

        # -----------------------------------------
        # Indian breads
        # -----------------------------------------

        "roti": {
            "calories": 297.0,
            "protein": 9.6,
            "carbohydrates": 55.0,
            "fat": 3.7,
            "fiber": 10.0
        },

        "chapati": {
            "calories": 297.0,
            "protein": 9.6,
            "carbohydrates": 55.0,
            "fat": 3.7,
            "fiber": 10.0
        },

        "naan": {
            "calories": 260.0,
            "protein": 8.0,
            "carbohydrates": 45.0,
            "fat": 5.0,
            "fiber": 2.5
        },

        "paratha": {
            "calories": 300.0,
            "protein": 7.0,
            "carbohydrates": 45.0,
            "fat": 10.0,
            "fiber": 4.0
        },

        "aloo paratha": {
            "calories": 250.0,
            "protein": 6.0,
            "carbohydrates": 38.0,
            "fat": 8.0,
            "fiber": 4.0
        },

        # -----------------------------------------
        # Dal / legumes
        # -----------------------------------------

        "dal": {
            "calories": 116.0,
            "protein": 9.0,
            "carbohydrates": 20.0,
            "fat": 0.4,
            "fiber": 8.0
        },

        "dal tadka": {
            "calories": 140.0,
            "protein": 7.0,
            "carbohydrates": 18.0,
            "fat": 5.0,
            "fiber": 5.0
        },

        "rajma": {
            "calories": 140.0,
            "protein": 8.0,
            "carbohydrates": 22.0,
            "fat": 2.5,
            "fiber": 6.0
        },

        "chole": {
            "calories": 160.0,
            "protein": 8.0,
            "carbohydrates": 25.0,
            "fat": 4.0,
            "fiber": 7.0
        },

        "chana masala": {
            "calories": 160.0,
            "protein": 8.0,
            "carbohydrates": 25.0,
            "fat": 4.0,
            "fiber": 7.0
        },

        # -----------------------------------------
        # Breakfast
        # -----------------------------------------

        "poha": {
            "calories": 180.0,
            "protein": 3.5,
            "carbohydrates": 28.0,
            "fat": 6.0,
            "fiber": 2.5
        },

        "upma": {
            "calories": 150.0,
            "protein": 4.0,
            "carbohydrates": 24.0,
            "fat": 4.5,
            "fiber": 2.0
        },

        "idli": {
            "calories": 130.0,
            "protein": 4.0,
            "carbohydrates": 26.0,
            "fat": 0.5,
            "fiber": 1.5
        },

        "dosa": {
            "calories": 168.0,
            "protein": 4.0,
            "carbohydrates": 30.0,
            "fat": 3.5,
            "fiber": 1.5
        },

        "masala dosa": {
            "calories": 180.0,
            "protein": 4.0,
            "carbohydrates": 30.0,
            "fat": 5.0,
            "fiber": 2.0
        },

        # -----------------------------------------
        # Snacks
        # -----------------------------------------

        "samosa": {
            "calories": 308.0,
            "protein": 6.0,
            "carbohydrates": 32.0,
            "fat": 17.0,
            "fiber": 3.0
        },

        "pakode": {
            "calories": 280.0,
            "protein": 6.0,
            "carbohydrates": 30.0,
            "fat": 15.0,
            "fiber": 4.0
        },

        "pakora": {
            "calories": 280.0,
            "protein": 6.0,
            "carbohydrates": 30.0,
            "fat": 15.0,
            "fiber": 4.0
        },

        "paani puri": {
            "calories": 200.0,
            "protein": 4.0,
            "carbohydrates": 30.0,
            "fat": 7.0,
            "fiber": 3.0
        },

        "pani puri": {
            "calories": 200.0,
            "protein": 4.0,
            "carbohydrates": 30.0,
            "fat": 7.0,
            "fiber": 3.0
        },

        "vada": {
            "calories": 280.0,
            "protein": 7.0,
            "carbohydrates": 32.0,
            "fat": 14.0,
            "fiber": 5.0
        },

        # -----------------------------------------
        # Vegetables / curries
        # -----------------------------------------

        "aloo": {
            "calories": 120.0,
            "protein": 2.5,
            "carbohydrates": 20.0,
            "fat": 3.0,
            "fiber": 3.0
        },

        "aloo gobi": {
            "calories": 120.0,
            "protein": 3.0,
            "carbohydrates": 15.0,
            "fat": 5.0,
            "fiber": 4.0
        },

        "mixed vegetables": {
            "calories": 100.0,
            "protein": 3.0,
            "carbohydrates": 12.0,
            "fat": 4.0,
            "fiber": 4.0
        },

        "palak": {
            "calories": 80.0,
            "protein": 3.0,
            "carbohydrates": 8.0,
            "fat": 4.0,
            "fiber": 3.0
        },

        # -----------------------------------------
        # Paneer / dairy
        # -----------------------------------------

        "paneer": {
            "calories": 265.0,
            "protein": 18.0,
            "carbohydrates": 1.2,
            "fat": 20.0,
            "fiber": 0.0
        },

        "palak paneer": {
            "calories": 180.0,
            "protein": 8.0,
            "carbohydrates": 8.0,
            "fat": 13.0,
            "fiber": 2.0
        },

        "butter chicken": {
            "calories": 180.0,
            "protein": 12.0,
            "carbohydrates": 8.0,
            "fat": 12.0,
            "fiber": 1.0
        },

        # -----------------------------------------
        # Fruits
        # -----------------------------------------

        "banana": {
            "calories": 89.0,
            "protein": 1.1,
            "carbohydrates": 23.0,
            "fat": 0.3,
            "fiber": 2.6
        },

        "apple": {
            "calories": 52.0,
            "protein": 0.3,
            "carbohydrates": 14.0,
            "fat": 0.2,
            "fiber": 2.4
        },

        "orange": {
            "calories": 47.0,
            "protein": 0.9,
            "carbohydrates": 12.0,
            "fat": 0.1,
            "fiber": 2.4
        },

        # -----------------------------------------
        # Eggs / protein
        # -----------------------------------------

        "egg": {
            "calories": 143.0,
            "protein": 12.6,
            "carbohydrates": 0.7,
            "fat": 9.5,
            "fiber": 0.0
        },

        "omelette": {
            "calories": 154.0,
            "protein": 10.0,
            "carbohydrates": 1.5,
            "fat": 12.0,
            "fiber": 0.0
        },

        "bhatura": {
            "calories": 330.0,
            "protein": 7.0,
            "carbohydrates": 48.0,
            "fat": 12.0,
            "fiber": 2.0
        }
    }


    def get_nutrition(
        self,
        food_name: str,
        weight_g: float
    ) -> Nutrition:

        key = self._normalize_food_name(
            food_name
        )

        data = self.FOOD_DATABASE.get(
            key
        )

        if data is None:
            raise ValueError(
                f"Nutrition data not available "
                f"for food: {food_name}"
            )

        if weight_g <= 0:
            raise ValueError(
                "Food weight must be greater than zero"
            )

        multiplier = weight_g / 100.0

        return Nutrition(
            calories=data["calories"] * multiplier,
            protein=data["protein"] * multiplier,
            carbohydrates=data["carbohydrates"] * multiplier,
            fat=data["fat"] * multiplier,
            fiber=data["fiber"] * multiplier
        )


    def has_nutrition(
        self,
        food_name: str
    ) -> bool:

        key = self._normalize_food_name(
                food_name
            )

        return key in self.FOOD_DATABASE


    def _normalize_food_name(
        self,
        food_name: str
    ) -> str:

        return (
            food_name
            .lower()
            .strip()
            .replace(
                "_",
                " "
            )
        )