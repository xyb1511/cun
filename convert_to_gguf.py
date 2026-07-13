"""
将训练好的 TinyGPT 模型转换为 GGUF 格式。
使用 gguf 库创建标准 GGUF 文件，采用 GPT-2 架构。
"""

import torch
import json
import os
import numpy as np
from gguf import GGUFWriter, GGMLQuantizationType, Keys, constants

# ============================================================
# 配置
# ============================================================

MODEL_DIR = "/workspace/chat_model"
OUTPUT_GGUF = "/workspace/chat_model.gguf"

# 模型超参数
D_MODEL = 256
N_HEADS = 4
N_LAYERS = 4
N_EMBD = 256
MAX_SEQ_LEN = 128
FFN_DIM = D_MODEL * 4  # 1024

# ============================================================
# 加载模型
# ============================================================

checkpoint = torch.load(os.path.join(MODEL_DIR, "model.pt"), map_location="cpu", weights_only=False)
state_dict = checkpoint['model_state_dict']
char_to_id = checkpoint['char_to_id']
id_to_char = checkpoint['id_to_char']
vocab_size = checkpoint['vocab_size']

# ============================================================
# 创建 GGUF
# ============================================================

# 架构使用 gpt2 (llama.cpp 原生支持的架构)
ARCH = "gpt2"
writer = GGUFWriter(OUTPUT_GGUF, ARCH)

# 通用元数据
writer.add_architecture()
writer.add_uint32(Keys.LLM.BLOCK_COUNT, N_LAYERS)
writer.add_uint32(Keys.LLM.CONTEXT_LENGTH, MAX_SEQ_LEN)
writer.add_uint32(Keys.LLM.EMBEDDING_LENGTH, N_EMBD)
writer.add_uint32(Keys.LLM.FEED_FORWARD_LENGTH, FFN_DIM)
writer.add_uint32(constants.KEY_ATTENTION_HEAD_COUNT, N_HEADS)
writer.add_float32(constants.KEY_ATTENTION_LAYERNORM_EPS, 1e-5)
writer.add_uint32(Keys.LLM.VOCAB_SIZE, vocab_size)

# 模型信息
writer.add_string(Keys.General.NAME, "TinyChatGPT")
writer.add_string(Keys.General.AUTHOR, "Trained on CPU")
writer.add_string(Keys.General.DESCRIPTION, "A tiny 4.5M parameter GPT-2 style chat model trained on conversational data.")

# Tokenizer
writer.add_uint32(Keys.Tokenizer.BOS_ID, char_to_id.get("<BOS>", 0))
writer.add_uint32(Keys.Tokenizer.EOS_ID, char_to_id.get("<EOS>", 0))
writer.add_uint32(Keys.Tokenizer.PAD_ID, char_to_id.get("<PAD>", 0))
writer.add_uint32(Keys.Tokenizer.UNK_ID, char_to_id.get("<UNK>", 0))
writer.add_uint32(Keys.Tokenizer.SEP_ID, char_to_id.get("<SEP>", 0))

# Tokenizer 列表
tokens = [""] * vocab_size
for char, idx in char_to_id.items():
    tokens[idx] = char
writer.add_token_list(tokens)

# Tokenizer 模型类型
writer.add_string(Keys.Tokenizer.MODEL, "char")

# 添加 tokenizer JSON
with open(os.path.join(MODEL_DIR, "tokenizer.json"), "r") as f:
    tokenizer_json = f.read()
writer.add_string(Keys.Tokenizer.HF_JSON, tokenizer_json)

# ============================================================
# 映射张量名到 GGUF 格式
# ============================================================

# 打印 state_dict 的键，了解结构
print("模型张量键:")
for k, v in state_dict.items():
    print(f"  {k}: {v.shape}")

# 映射张量
# PyTorch TransformerDecoder 使用的命名:
# transformer.layers.{i}.self_attn.in_proj_weight -> 需要拆分为 Q, K, V
# transformer.layers.{i}.self_attn.in_proj_bias -> 需要拆分
# transformer.layers.{i}.self_attn.out_proj.weight
# transformer.layers.{i}.self_attn.out_proj.bias
# transformer.layers.{i}.linear1.weight (ffn up)
# transformer.layers.{i}.linear1.bias
# transformer.layers.{i}.linear2.weight (ffn down)
# transformer.layers.{i}.linear2.bias
# transformer.layers.{i}.norm1.weight (attention norm)
# transformer.layers.{i}.norm1.bias
# transformer.layers.{i}.norm2.weight (ffn norm)
# transformer.layers.{i}.norm2.bias
# transformer.layers.{i}.norm3.weight (after attention, before ffn in some implementations)
# transformer.layers.{i}.norm3.bias

# 添加 token embedding
writer.add_tensor("token_embd.weight", state_dict["token_embedding.weight"].numpy())

# 添加 position embedding
writer.add_tensor("position_embd.weight", state_dict["position_embedding.weight"].numpy())

# 添加各层
for i in range(N_LAYERS):
    prefix = f"transformer.layers.{i}"

    # Attention norm
    writer.add_tensor(f"blk.{i}.attn_norm.weight", state_dict[f"{prefix}.norm1.weight"].numpy())
    writer.add_tensor(f"blk.{i}.attn_norm.bias", state_dict[f"{prefix}.norm1.bias"].numpy())

    # 拆分 in_proj_weight 为 Q, K, V
    in_proj_weight = state_dict[f"{prefix}.self_attn.in_proj_weight"].numpy()
    in_proj_bias = state_dict[f"{prefix}.self_attn.in_proj_bias"].numpy()

    # in_proj_weight shape: (3 * d_model, d_model) = (768, 256)
    # Split into Q, K, V each of shape (d_model, d_model) = (256, 256)
    q_w, k_w, v_w = np.split(in_proj_weight, 3, axis=0)
    q_b, k_b, v_b = np.split(in_proj_bias, 3, axis=0)

    writer.add_tensor(f"blk.{i}.attn_q.weight", q_w)
    writer.add_tensor(f"blk.{i}.attn_k.weight", k_w)
    writer.add_tensor(f"blk.{i}.attn_v.weight", v_w)
    writer.add_tensor(f"blk.{i}.attn_q.bias", q_b)
    writer.add_tensor(f"blk.{i}.attn_k.bias", k_b)
    writer.add_tensor(f"blk.{i}.attn_v.bias", v_b)

    # Output projection
    writer.add_tensor(f"blk.{i}.attn_output.weight", state_dict[f"{prefix}.self_attn.out_proj.weight"].numpy())
    writer.add_tensor(f"blk.{i}.attn_output.bias", state_dict[f"{prefix}.self_attn.out_proj.bias"].numpy())

    # FFN norm
    # In PyTorch TransformerDecoder, norm3 is after the second sublayer (FFN)
    writer.add_tensor(f"blk.{i}.ffn_norm.weight", state_dict[f"{prefix}.norm3.weight"].numpy())
    writer.add_tensor(f"blk.{i}.ffn_norm.bias", state_dict[f"{prefix}.norm3.bias"].numpy())

    # FFN
    # linear1 is the first FFN layer (up projection)
    writer.add_tensor(f"blk.{i}.ffn_gate.weight", state_dict[f"{prefix}.linear1.weight"].numpy())
    writer.add_tensor(f"blk.{i}.ffn_gate.bias", state_dict[f"{prefix}.linear1.bias"].numpy())
    # For GPT-2, we don't have a separate ffn_up, so we'll use ffn_gate only
    # linear2 is the down projection
    writer.add_tensor(f"blk.{i}.ffn_down.weight", state_dict[f"{prefix}.linear2.weight"].numpy())
    writer.add_tensor(f"blk.{i}.ffn_down.bias", state_dict[f"{prefix}.linear2.bias"].numpy())

# 输出层
writer.add_tensor("output_norm.weight", state_dict["ln_f.weight"].numpy())
writer.add_tensor("output_norm.bias", state_dict["ln_f.bias"].numpy())
writer.add_tensor("output.weight", state_dict["lm_head.weight"].numpy())

# 写入文件
writer.write_header_to_file()
writer.write_kv_data_to_file()
writer.write_tensors_to_file()

writer.close()

print(f"\nGGUF 模型已保存到: {OUTPUT_GGUF}")

# 检查文件大小
size_mb = os.path.getsize(OUTPUT_GGUF) / (1024 * 1024)
print(f"文件大小: {size_mb:.2f} MB")