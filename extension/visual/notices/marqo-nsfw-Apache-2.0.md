# Marqo nsfw-image-detection-384

Model: https://huggingface.co/Marqo/nsfw-image-detection-384
Revision: 0c26ec22111b83f106d72a55f611ec35962bcb65
Copyright Marqo. Licensed under the Apache License, Version 2.0 (as declared on the model card).
You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software distributed under the
License is distributed on an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND,
either express or implied. See the License for the specific language governing permissions
and limitations under the License.

Modifications: the weights were rebuilt in TensorFlow and stored in half precision, as a
TensorFlow.js graph model (models/marqo) and a TFLite file (Android), by
android/visual-eval/convert-marqo.py. The model itself is unchanged.
