#!/usr/bin/env python3
"""Rebuilds Marqo's NSFW picture model in plain TensorFlow and writes the files the apps run.

Source: https://huggingface.co/Marqo/nsfw-image-detection-384, revision
0c26ec22111b83f106d72a55f611ec35962bcb65 (timm vit_tiny_patch16_384, 5.6M parameters, Apache-2.0).
It is the second opinion on pictures N017 finds borderline (decisions.js marqoSecondOpinion).

The ViT is written out here op by op from the safetensors weights, so no ONNX or PyTorch
graph conversion is involved. Input: one 384x384 RGB picture, values 0..255, shape
[1,384,384,3] (the model scales it to -1..1 itself). Output: `nsfw`, the NSFW probability, [1,1].

Usage (TensorFlow 2.16.2, tensorflowjs, timm + torch for the parity check):
  convert-marqo.py <model.safetensors> <out dir> [photos dir for the parity check]
Writes <out>/saved, <out>/tfjs (float16 graph model) and <out>/marqo_f16.tflite.
"""
import os, sys, glob, subprocess, numpy as np, tensorflow as tf
from safetensors.numpy import load_file

src, out = sys.argv[1], sys.argv[2]
photos = sys.argv[3] if len(sys.argv) > 3 else None
w = {k: tf.constant(v) for k, v in load_file(src).items()}
DEPTH, HEADS, DIM, EDGE = 12, 3, 192, 384
HEAD_DIM = DIM // HEADS
patch_kernel = tf.transpose(w['patch_embed.proj.weight'], (2, 3, 1, 0))


def dense(x, name):
    return tf.matmul(x, w[name + '.weight'], transpose_b=True) + w[name + '.bias']


def norm(x, name):
    mean, var = tf.nn.moments(x, axes=[-1], keepdims=True)
    return (x - mean) * tf.math.rsqrt(var + 1e-6) * w[name + '.weight'] + w[name + '.bias']


def gelu(x, exact_op):
    # timm uses the exact GELU. TFLite has a GELU builtin; TF.js has Erf.
    if exact_op:
        return tf.nn.gelu(x, approximate=False)
    return 0.5 * x * (1.0 + tf.math.erf(x * 0.7071067811865476))


def vit(pixels, exact_op):
    x = pixels / 127.5 - 1.0
    x = tf.nn.conv2d(x, patch_kernel, 16, 'VALID') + w['patch_embed.proj.bias']
    x = tf.reshape(x, [1, (EDGE // 16) ** 2, DIM])
    x = tf.concat([w['cls_token'], x], axis=1) + w['pos_embed']
    tokens = x.shape[1]
    for i in range(DEPTH):
        b = f'blocks.{i}.'
        qkv = tf.reshape(dense(norm(x, b + 'norm1'), b + 'attn.qkv'), [1, tokens, 3, HEADS, HEAD_DIM])
        qkv = tf.transpose(qkv, (2, 0, 3, 1, 4))
        q, k, v = qkv[0], qkv[1], qkv[2]
        attn = tf.nn.softmax(tf.matmul(q, k, transpose_b=True) * (HEAD_DIM ** -0.5), axis=-1)
        y = tf.reshape(tf.transpose(tf.matmul(attn, v), (0, 2, 1, 3)), [1, tokens, DIM])
        x = x + dense(y, b + 'attn.proj')
        x = x + dense(gelu(dense(norm(x, b + 'norm2'), b + 'mlp.fc1'), exact_op), b + 'mlp.fc2')
    logits = dense(norm(x, 'norm')[:, 0], 'head')
    return tf.nn.softmax(logits, axis=-1)[:, :1]  # label_names: ["NSFW", "SFW"]


def vit_flat(pixels):
    """The same network with every product as a plain 2-D MatMul, for TF.js: its WebAssembly
    BatchMatMul has no fast path (measured: 7 s a picture, 97% of the time), its MatMul has."""
    def dense2(x, name):
        return tf.matmul(x, w[name + '.weight'], transpose_b=True) + w[name + '.bias']
    x = pixels / 127.5 - 1.0
    x = tf.nn.conv2d(x, patch_kernel, 16, 'VALID') + w['patch_embed.proj.bias']
    x = tf.reshape(x, [(EDGE // 16) ** 2, DIM])
    x = tf.concat([w['cls_token'][0], x], axis=0) + w['pos_embed'][0]
    for i in range(DEPTH):
        b = f'blocks.{i}.'
        qkv = dense2(norm(x, b + 'norm1'), b + 'attn.qkv')
        heads = []
        for h in range(HEADS):
            q = qkv[:, h * HEAD_DIM:(h + 1) * HEAD_DIM] * (HEAD_DIM ** -0.5)
            k = qkv[:, DIM + h * HEAD_DIM:DIM + (h + 1) * HEAD_DIM]
            v = qkv[:, 2 * DIM + h * HEAD_DIM:2 * DIM + (h + 1) * HEAD_DIM]
            heads.append(tf.matmul(tf.nn.softmax(tf.matmul(q, k, transpose_b=True), axis=-1), v))
        x = x + dense2(tf.concat(heads, axis=1), b + 'attn.proj')
        x = x + dense2(gelu(dense2(norm(x, b + 'norm2'), b + 'mlp.fc1'), False), b + 'mlp.fc2')
    logits = dense2(norm(x, 'norm')[:1], 'head')
    return tf.nn.softmax(logits, axis=-1)[:, :1]


spec = tf.TensorSpec([1, EDGE, EDGE, 3], tf.float32, name='pixels')
for_js = tf.function(lambda pixels: {'nsfw': vit_flat(pixels)}, input_signature=[spec])
for_lite = tf.function(lambda pixels: {'nsfw': vit(pixels, True)}, input_signature=[spec])

saved = os.path.join(out, 'saved')
tf.saved_model.save(tf.Module(), saved, signatures=for_js)
subprocess.run(['tensorflowjs_converter', '--input_format=tf_saved_model', '--output_format=tfjs_graph_model',
                '--signature_name=serving_default', '--quantize_float16=*', '--weight_shard_size_bytes=4194304',
                saved, os.path.join(out, 'tfjs')], check=True)

converter = tf.lite.TFLiteConverter.from_concrete_functions([for_lite.get_concrete_function()])
converter.optimizations = [tf.lite.Optimize.DEFAULT]
converter.target_spec.supported_types = [tf.float16]
lite = os.path.join(out, 'marqo_f16.tflite')
open(lite, 'wb').write(converter.convert())
print('written', saved, lite, os.path.getsize(lite))

if photos:
    # Parity with the published model: same picture, same preparation (timm: shortest side
    # to 384 bicubic, centre crop), ours against timm's.
    import timm, torch
    from PIL import Image
    ref = timm.create_model('hf_hub:Marqo/nsfw-image-detection-384', pretrained=True).eval()
    tr = timm.data.create_transform(**timm.data.resolve_model_data_config(ref), is_training=False)
    interp = tf.lite.Interpreter(model_path=lite); interp.allocate_tensors()
    li, lo = interp.get_input_details()[0]['index'], interp.get_output_details()[0]['index']
    worst_tf = worst_lite = 0.0
    for f in sorted(glob.glob(os.path.join(photos, '*.jpg'))):
        t = tr(Image.open(f).convert('RGB')).unsqueeze(0)
        with torch.no_grad():
            expect = float(ref(t).softmax(-1)[0, 0])
        pixels = ((t[0].permute(1, 2, 0).numpy() * 0.5 + 0.5) * 255.0)[None].astype(np.float32)
        got_tf = float(for_js(tf.constant(pixels))['nsfw'][0, 0])
        interp.set_tensor(li, pixels); interp.invoke(); got_lite = float(interp.get_tensor(lo)[0, 0])
        worst_tf, worst_lite = max(worst_tf, abs(got_tf - expect)), max(worst_lite, abs(got_lite - expect))
    print(f'parity: largest difference TF {worst_tf:.5f}, TFLite f16 {worst_lite:.5f}')
