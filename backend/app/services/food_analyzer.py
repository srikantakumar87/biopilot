from dataclasses import dataclass

from app.services.food_recognition import (
    FoodCandidate,
    FoodRecognitionService
)

from app.services.nutrition_service import (
    NutritionService
)


@dataclass
class FoodAnalysis:

    food_name: str

    calories: float

    protein: float

    carbohydrates: float

    fat: float

    fiber: float

    confidence: float

    estimated_weight_g: float

    candidates: list[FoodCandidate]


class FoodAnalyzer:

    def __init__(
        self
    ):

        self.recognition_service = (
            FoodRecognitionService()
        )

        self.nutrition_service = (
            NutritionService()
        )

    def analyze(
        self,
        image_path: str
    ) -> FoodAnalysis:

        recognition = (
            self.recognition_service
            .recognize(
                image_path
            )
        )

        estimated_weight_g = (
            self._estimate_portion(
                recognition.food_name
            )
        )

        nutrition = (
            self.nutrition_service
            .get_nutrition(

                food_name=
                    recognition.food_name,

                weight_g=
                    estimated_weight_g
            )
        )

        return FoodAnalysis(

            food_name=
                recognition.food_name,

            calories=
                nutrition.calories,

            protein=
                nutrition.protein,

            carbohydrates=
                nutrition.carbohydrates,

            fat=
                nutrition.fat,

            fiber=
                nutrition.fiber,

            confidence=
                recognition.confidence,

            estimated_weight_g=
                estimated_weight_g,

            candidates=
                recognition.candidates
        )

    def _estimate_portion(
        self,
        food_name: str
    ) -> float:

        portions = {

            # -----------------------------------------
            # Individual breads
            # -----------------------------------------

            "Roti": 50.0,
            "Chapati": 50.0,
            "Naan": 100.0,
            "Paratha": 100.0,
            "Aloo Paratha": 120.0,

            # -----------------------------------------
            # Rice dishes
            # -----------------------------------------

            "Rice": 200.0,
            "Fried Rice": 200.0,
            "Biryani": 250.0,
            "Pulao": 200.0,

            # -----------------------------------------
            # Dal / curry
            # -----------------------------------------

            "Dal": 200.0,
            "Dal Tadka": 200.0,
            "Rajma": 200.0,
            "Chole": 200.0,
            "Chana Masala": 200.0,

            # -----------------------------------------
            # Breakfast
            # -----------------------------------------

            "Dosa": 120.0,
            "Masala Dosa": 180.0,
            "Idli": 120.0,
            "Poha": 200.0,
            "Upma": 200.0,

            # -----------------------------------------
            # Fried snacks
            # -----------------------------------------

            "Samosa": 100.0,
            "Pakode": 100.0,
            "Pakora": 100.0,
            "Paani Puri": 100.0,
            "Pani Puri": 100.0,
            "Vada": 100.0,

            # -----------------------------------------
            # Vegetables
            # -----------------------------------------

            "Aloo": 150.0,
            "Aloo Gobi": 200.0,
            "Mixed Vegetables": 200.0,
            "Palak": 200.0,

            # -----------------------------------------
            # Paneer
            # -----------------------------------------

            "Paneer": 150.0,
            "Palak Paneer": 200.0,

            # -----------------------------------------
            # Eggs
            # -----------------------------------------

            "Egg": 50.0,
            "Omelette": 100.0,

            # -----------------------------------------
            # Fruits
            # -----------------------------------------

            "Banana": 120.0,
            "Apple": 180.0,
            "Orange": 150.0
        }

        return portions.get(
            food_name,
            150.0
        )

        