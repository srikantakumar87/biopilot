from dataclasses import dataclass
from pathlib import Path

import torch
from PIL import Image

from transformers import (
    AutoImageProcessor,
    AutoModelForImageClassification
)


@dataclass
class FoodCandidate:

    food_name: str

    confidence: float


@dataclass
class FoodRecognition:

    food_name: str

    confidence: float

    candidates: list[FoodCandidate]


class FoodRecognitionService:

    """
    Local Indian food recognition service.

    The model runs on the BioPilot backend.
    """

    MODEL_NAME = (
        "dima806/indian_food_image_detection"
    )

    TOP_K = 5


    def __init__(
        self
    ):

        self.device = (
            "cuda"
            if torch.cuda.is_available()
            else "cpu"
        )

        print(
            "Loading food recognition model "
            f"on {self.device}..."
        )

        self.processor = (
            AutoImageProcessor
            .from_pretrained(
                self.MODEL_NAME
            )
        )

        self.model = (
            AutoModelForImageClassification
            .from_pretrained(
                self.MODEL_NAME
            )
        )

        self.model.to(
            self.device
        )

        self.model.eval()

        print(
            "Food recognition model loaded."
        )


    def recognize(
        self,
        image_path: str
    ) -> FoodRecognition:

        path = Path(
            image_path
        )

        if not path.exists():

            raise FileNotFoundError(
                f"Food image not found: {path}"
            )

        image = (
            Image.open(path)
            .convert("RGB")
        )

        inputs = (
            self.processor(
                images=image,
                return_tensors="pt"
            )
        )

        inputs = {

            key: value.to(
                self.device
            )

            for key, value
            in inputs.items()
        }

        with torch.no_grad():

            outputs = (
                self.model(
                    **inputs
                )
            )

            probabilities = (
                torch.softmax(
                    outputs.logits,
                    dim=-1
                )
            )[0]

        top_probabilities, top_ids = (
            torch.topk(
                probabilities,
                k=min(
                    self.TOP_K,
                    probabilities.size(0)
                )
            )
        )

        candidates = []

        for confidence, food_id in zip(
            top_probabilities,
            top_ids
        ):

            food_name = (
                self.model.config.id2label[
                    food_id.item()
                ]
            )

            food_name = (
                self._normalize_food_name(
                    food_name
                )
            )

            candidates.append(

                FoodCandidate(

                    food_name=
                        food_name,

                    confidence=
                        float(
                            confidence.item()
                        )
                )
            )

        best_candidate = (
            candidates[0]
        )

        return FoodRecognition(

            food_name=
                best_candidate.food_name,

            confidence=
                best_candidate.confidence,

            candidates=
                candidates
        )


    def _normalize_food_name(
        self,
        food_name: str
    ) -> str:

        return (
            food_name
            .replace(
                "_",
                " "
            )
            .strip()
            .title()
        )