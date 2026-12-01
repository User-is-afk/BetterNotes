import tempfile
import unittest
from pathlib import Path

import numpy as np
from PIL import Image

from evaluate import decode, edit_distance, german_image_tensor, inria_image_tensor, search_words
from prepare import join_words, split_brush_strokes


class HandwritingEvaluationTest(unittest.TestCase):
    def test_ctc_collapses_repeats_before_discarding_blanks(self):
        symbols = [1, 1, 0, 1, 2, 2, 0]
        logits = np.eye(3)[symbols][None, ...]
        self.assertEqual("aab", decode(logits, ["", "a", "b"]))

    def test_correct_scoring_for_german_diacritics(self):
        self.assertEqual(0, edit_distance("Straße", "Straße"))
        self.assertEqual(2, edit_distance("Straße", "Strasse"))
        self.assertEqual(["ubung", "grosse", "strasse"], search_words("Übung, Größe, Straße"))

    def test_join_does_not_draw_between_words_or_large_jumps(self):
        first = np.array([[0, 0], [1, 1], [1, 25], [2, 26]])
        second = np.array([[0, 0], [2, 1]])
        paths = list(join_words([("one", first), ("two", second)]))
        self.assertEqual([[[0, 0], [1, 1]], [[1, 25], [2, 26]], [[17, 0], [19, 1]]], [path.tolist() for path in paths])

    def test_brush_pen_lift_keeps_the_final_point(self):
        points = np.array([[10, 5, 0], [12, 6, 1], [20, 10, 1], [25, 15, 1]])
        paths = split_brush_strokes(points)
        self.assertEqual([[[0, 0], [6, 3]], [[30, 15]], [[45, 30]]], [path.tolist() for path in paths])

    def test_specialist_inputs_preserve_white_padding(self):
        config = {"image_height": 64, "max_width": 1024, "output_stride": 4, "preprocessing": {"scale": 1 / 255}}
        with tempfile.TemporaryDirectory() as directory:
            image = Path(directory) / "black.png"
            Image.new("RGB", (2, 5), "black").save(image)
            german = german_image_tensor(image, config)
            inria = inria_image_tensor(image)

        self.assertEqual((1, 1, 64, 28), german.shape)
        self.assertTrue(np.all(german[:, :, :, :26] == 0))
        self.assertTrue(np.all(german[:, :, :, 26:] == 1))
        self.assertEqual((1, 3, 96, 70), inria.shape)
        self.assertTrue(np.all(inria[:, :, :, 16:-16] == 1))
        self.assertTrue(np.all(inria[:, :, :, :16] == 0))
        self.assertTrue(np.all(inria[:, :, :, -16:] == 0))

    def test_german_input_preserves_proportions_at_the_width_limit(self):
        config = {"image_height": 64, "max_width": 100, "output_stride": 4, "preprocessing": {"scale": 1 / 255}}
        with tempfile.TemporaryDirectory() as directory:
            image = Path(directory) / "wide.png"
            Image.new("L", (100, 10), 0).save(image)
            german = german_image_tensor(image, config)

        self.assertEqual((1, 1, 64, 100), german.shape)
        self.assertTrue(np.all(german[:, :, :27, :] == 1))
        self.assertTrue(np.all(german[:, :, 27:37, :] == 0))
        self.assertTrue(np.all(german[:, :, 37:, :] == 1))
