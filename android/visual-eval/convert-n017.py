#!/usr/bin/env python3
"""Converts Wingman Jr.'s N017 graph model (TensorFlow.js) to the TFLite file the Android app runs.

Source: https://github.com/wingman-jr-addon/wingman_jr, commit bd88a5f318a11813f60b5a456932ada657288d01,
models/n017_graph_model (float32 weights, Apache-2.0). The TF.js converter cannot read graph models,
so the GraphDef is rebuilt here: the weights are put back into their Const nodes and TF.js's fused
ops (_FusedConv2D, FusedDepthwiseConv2dNative, _FusedMatMul; only BiasAdd and Relu fused) are split
into plain TensorFlow ops. Output: one input `images` 1x224x224x3, one output `unsafe_score` 1x1.

Usage (TensorFlow 2.16.2): convert-n017.py <dir with model.json and shards> <out.tflite> [f16]
Provenance and parity: n017-tflite.json.
"""
import json, sys, os, numpy as np, tensorflow as tf
from google.protobuf import json_format
from tensorflow.core.framework import graph_pb2
src, out = sys.argv[1], sys.argv[2]
m = json.load(open(os.path.join(src, 'model.json')))
g = json_format.ParseDict(m['modelTopology'], graph_pb2.GraphDef(), ignore_unknown_fields=True)
blob = b''.join(open(os.path.join(src, p), 'rb').read() for grp in m['weightsManifest'] for p in grp['paths'])
vals, off = {}, 0
for grp in m['weightsManifest']:
    for w in grp['weights']:
        dt = {'float32': np.float32, 'int32': np.int32}[w['dtype']]
        n = int(np.prod(w['shape'])) if w['shape'] else 1
        vals[w['name']] = np.frombuffer(blob, dt, n, off).reshape(w['shape']); off += n * 4
assert off == len(blob), (off, len(blob))
nodes = {n.name: n for n in g.node}
for name, v in vals.items():
    node = nodes[name]
    node.attr['value'].tensor.CopyFrom(tf.make_tensor_proto(v))
    node.attr['dtype'].type = node.attr['value'].tensor.dtype
for n in g.node:  # drop tfjs-only attrs that TF does not know
    for k in list(n.attr):
        if k.startswith('_'): del n.attr[k]
from tensorflow.core.framework import node_def_pb2
BASE={'_FusedConv2D':'Conv2D','FusedDepthwiseConv2dNative':'DepthwiseConv2dNative','_FusedMatMul':'MatMul'}
KEEP={'Conv2D':['T','strides','padding','data_format','dilations','explicit_paddings','use_cudnn_on_gpu'],
      'DepthwiseConv2dNative':['T','strides','padding','data_format','dilations','explicit_paddings'],
      'MatMul':['T','transpose_a','transpose_b']}
newnodes=[]
for n in g.node:
    if n.op not in BASE: newnodes.append(n); continue
    ops=[x.decode() for x in n.attr['fused_ops'].list.s]
    assert ops in (['BiasAdd'],['BiasAdd','Relu']), ops
    base=node_def_pb2.NodeDef(name=n.name+'/base', op=BASE[n.op]); base.input.extend(n.input[:2])
    for k in KEEP[base.op]:
        if k in n.attr: base.attr[k].CopyFrom(n.attr[k])
    if base.op=='DepthwiseConv2dNative' and not base.attr['explicit_paddings'].list.i: del base.attr['explicit_paddings']
    bias=node_def_pb2.NodeDef(name=n.name+('/bias' if len(ops)>1 else ''), op='BiasAdd'); bias.input.extend([base.name, n.input[2]])
    bias.attr['T'].CopyFrom(n.attr['T'])
    if base.op!='MatMul': bias.attr['data_format'].CopyFrom(n.attr['data_format'])
    newnodes += [base, bias]
    if len(ops)>1:
        r=node_def_pb2.NodeDef(name=n.name, op='Relu'); r.input.append(bias.name); r.attr['T'].CopyFrom(n.attr['T']); newnodes.append(r)
del g.node[:]; g.node.extend(newnodes)
def imp():
    tf.compat.v1.import_graph_def(g, name='')
fn = tf.compat.v1.wrap_function(imp, [])
f = fn.prune(fn.graph.get_tensor_by_name('images:0'), fn.graph.get_tensor_by_name('Identity_1:0'))
conv = tf.lite.TFLiteConverter.from_concrete_functions([f], fn)
conv.target_spec.supported_ops = [tf.lite.OpsSet.TFLITE_BUILTINS]
if len(sys.argv) > 3 and sys.argv[3] == 'f16':
    conv.optimizations = [tf.lite.Optimize.DEFAULT]; conv.target_spec.supported_types = [tf.float16]
open(out, 'wb').write(conv.convert())
print('ok', os.path.getsize(out))
