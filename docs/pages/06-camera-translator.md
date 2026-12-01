# Page 06 — Camera Translator

The image itself is the visual focus: a photographed page inside a quiet ruled paper frame, rather than ornamental artwork competing with the camera. The original open-book day/night masthead is preserved. The capture controls use the platform camera and gallery (the flash and live view belong to the native camera UI). A bounded image is displayed while OCR reads the passage locally. The capture is not added to the notebook; only a bounded in-memory text draft is carried forward.

Android uses the existing bundled Latin-script ML Kit dependency and image orientation handling. iOS uses Vision and enumerates supported recognition languages from the current request. Each line keeps its actual confidence score, and the text/line limit is explicit. New scan IDs distinguish separate captures. Cancellation and stale callbacks cannot replace a later scan.

References: https://developers.google.com/ml-kit/vision/text-recognition/v2/android ; https://developer.apple.com/documentation/vision/recognizing-text-in-images

The app does not install additional Android OCR scripts yet. Camera, permission, actual OCR and native image-layout checks require device testing.
