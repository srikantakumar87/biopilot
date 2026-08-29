from app.services.food_recognition import (
    FoodRecognitionService
)


recognizer = (
    FoodRecognitionService()
)


result = recognizer.recognize(
    "food.jpg"
)


print()

print(
    "Best prediction:"
)

print(
    f"{result.food_name} "
    f"({result.confidence * 100:.2f}%)"
)


print()

print(
    "Top predictions:"
)

for index, candidate in enumerate(
    result.candidates,
    start=1
):

    print(

        f"{index}. "

        f"{candidate.food_name} - "

        f"{candidate.confidence * 100:.2f}%"
    )