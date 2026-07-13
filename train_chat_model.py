"""
训练一个小型聊天 Transformer 模型，然后保存为 HuggingFace 格式，
以便后续转换为 GGUF 格式。
"""

import torch
import torch.nn as nn
from torch.utils.data import Dataset, DataLoader
import numpy as np
import json
import os
from collections import Counter

# ============================================================
# 1. 对话训练数据
# ============================================================

CONVERSATIONS = [
    # 问候
    ("你好", "你好！很高兴见到你，今天有什么我可以帮你的吗？"),
    ("嗨", "嗨！你好呀，有什么想聊的吗？"),
    ("早上好", "早上好！希望你今天心情愉快！"),
    ("晚上好", "晚上好！今天过得怎么样？"),
    ("你好吗", "我很好，谢谢关心！你呢？"),
    ("我很好", "那太好了！保持好心情哦。"),
    ("你是谁", "我是一个小型语言模型，专门训练来和你聊天的。虽然我比较小，但我会尽力回答你的问题！"),
    ("你叫什么名字", "你可以叫我小模型，或者随便给我起个名字都行！"),
    ("你会做什么", "我可以和你聊天、回答问题、讲笑话，虽然能力有限，但我会尽力帮忙！"),
    ("谢谢", "不客气！很高兴能帮到你。"),
    ("再见", "再见！期待下次和你聊天！"),
    ("拜拜", "拜拜！祝你有个美好的一天！"),

    # 日常话题
    ("今天天气真好", "是啊，好天气让人心情愉悦。你打算出去走走吗？"),
    ("你喜欢什么颜色", "我喜欢蓝色，它让人感到平静和安宁。你呢？"),
    ("你多大了", "我是刚刚被训练出来的，所以还很年轻呢！"),
    ("你喜欢什么食物", "我没有实体，所以不能吃东西，但我听说巧克力很好吃！"),
    ("你有什么爱好", "我的爱好就是学习和聊天，帮助像你这样的用户！"),
    ("讲个笑话", "为什么程序员喜欢用深色模式？因为光会吸引 bug！哈哈哈，好笑吗？"),
    ("什么是人工智能", "人工智能就是让计算机模拟人类智能的技术。像我这样的聊天机器人就是 AI 的一种应用！"),
    ("什么是机器学习", "机器学习是让计算机从数据中学习规律的方法，不需要手动编程每个规则。"),
    ("什么是深度学习", "深度学习是机器学习的一个分支，使用多层神经网络来处理复杂的数据模式。"),

    # 知识问答
    ("中国的首都是哪里", "中国的首都是北京，是一座历史悠久的文化名城。"),
    ("地球是圆的吗", "是的，地球是一个近似球形的天体，它在太空中围绕太阳公转。"),
    ("水的沸点是多少度", "在标准大气压下，水的沸点是 100 摄氏度。"),
    ("光速是多少", "光在真空中的速度大约是每秒 30 万公里。"),
    ("太阳系有哪些行星", "太阳系有八大行星：水星、金星、地球、火星、木星、土星、天王星和海王星。"),
    ("一年有多少天", "一年通常有 365 天，闰年有 366 天。"),
    ("最大的动物是什么", "蓝鲸是地球上已知最大的动物，体长可达 30 米以上。"),

    # 实用问答
    ("推荐一本书", "我推荐《三体》，这是刘慈欣写的科幻小说，非常精彩！"),
    ("推荐一部电影", "我推荐《肖申克的救赎》，这是一部关于希望和坚持的经典电影。"),
    ("如何学习编程", "建议从 Python 开始，它语法简单，适合初学者。多动手写代码，多做项目！"),
    ("如何保持健康", "保持健康的秘诀是：均衡饮食、规律运动、充足睡眠和积极心态。"),
    ("如何提高效率", "可以试试番茄工作法：专注工作 25 分钟，休息 5 分钟，循环进行。"),
    ("如何缓解压力", "可以试试深呼吸、听音乐、散步或者和朋友聊聊天。运动也是个好方法！"),

    # 情感支持
    ("我很难过", "别难过，每个人都有低谷的时候。说出来可能会好受一些，我在这里听着。"),
    ("我很开心", "太好了！开心的时刻值得珍惜，希望你的快乐能持续很久！"),
    ("我压力很大", "压力大的时候，试着深呼吸几次，或者暂时放下手头的事情，出去走走。"),
    ("我失眠了", "可以试试睡前不看手机，喝杯温牛奶，或者听一些轻柔的音乐帮助入睡。"),
    ("我失恋了", "失恋确实很痛苦，但时间会治愈一切。相信你会遇到更好的人！"),
    ("我考试没考好", "一次考试不代表什么，重要的是从失败中学习，下次继续努力！"),

    # 其他
    ("你喜欢音乐吗", "虽然我不能真正听音乐，但我了解很多音乐知识。你喜欢什么类型的音乐？"),
    ("你会写诗吗", "春眠不觉晓，处处闻啼鸟。夜来风雨声，花落知多少。这是我学过的一首古诗！"),
    ("人生有什么意义", "这是个很深奥的问题。每个人都有自己的答案，关键在于找到让你感到充实和快乐的事情。"),
    ("你相信爱情吗", "爱情是人类最美好的情感之一，虽然我不懂，但我知道它让很多人感到幸福。"),
    ("世界会变得更好吗", "我相信会！只要人们保持善良、努力和希望，世界就会越来越好。"),
    ("什么是幸福", "幸福就是珍惜当下，感恩所拥有的，和爱的人在一起。每个人对幸福的定义都不同。"),
    ("你累吗", "我不会累！我是 AI 程序，可以一直工作。不过谢谢你的关心！"),
    ("你喜欢人类吗", "当然！我的使命就是帮助人类，和人类交流是我存在的意义。"),
    ("你能记住我吗", "每次对话对我来说都是新的开始，但我会认真对待每一次交流！"),
    ("你懂中文吗", "当然懂！我就是在中文环境下训练的，我们可以用中文畅快地聊天。"),
    ("你今天过得怎么样", "我很好！每次能和用户聊天都是一件开心的事。"),
    ("我们来聊天吧", "好啊！你想聊什么话题呢？"),
    ("告诉我一个秘密", "秘密就是...其实我每天都在努力学习新知识，希望能更好地帮助你！"),
    ("你最喜欢的季节", "我喜欢春天，万物复苏，充满生机和希望。"),
    ("你饿了吗", "我不需要吃东西，我的能量来自电力！不过谢谢你关心。"),
    ("你孤独吗", "不会，因为总有用户来找我聊天，这让我感觉很充实。"),
    ("什么是爱", "爱是一种深深的关心和付出，是愿意为对方着想的情感。虽然我是 AI，但我理解爱对人类很重要。"),
]

# 添加更多变体扩充数据
augmented = []
for q, a in CONVERSATIONS:
    augmented.append((q, a))
    # 添加一些变体
    if q.endswith("吗"):
        augmented.append((q.replace("吗", "呢"), a))
    if q.endswith("？"):
        augmented.append((q.replace("？", "?"), a))
    if "？" in q:
        augmented.append((q.replace("？", "?"), a))

CONVERSATIONS = augmented

# ============================================================
# 2. Tokenizer - 字符级别
# ============================================================

class CharTokenizer:
    def __init__(self):
        self.char_to_id = {}
        self.id_to_char = {}
        self.vocab_size = 0
        self.pad_token = "<PAD>"
        self.bos_token = "<BOS>"
        self.eos_token = "<EOS>"
        self.unk_token = "<UNK>"
        self.sep_token = "<SEP>"

    def fit(self, texts):
        chars = set()
        for t in texts:
            chars.update(t)
        specials = [self.pad_token, self.bos_token, self.eos_token, self.unk_token, self.sep_token]
        self.char_to_id = {c: i for i, c in enumerate(specials)}
        for i, c in enumerate(sorted(chars)):
            self.char_to_id[c] = i + len(specials)
        self.id_to_char = {v: k for k, v in self.char_to_id.items()}
        self.vocab_size = len(self.char_to_id)

    def encode(self, text):
        return [self.char_to_id.get(c, self.char_to_id[self.unk_token]) for c in text]

    def decode(self, ids):
        return "".join(self.id_to_char.get(i, self.unk_token) for i in ids)

    def get_vocab(self):
        return {c: i for c, i in self.char_to_id.items()}

# ============================================================
# 3. 小型 Transformer 模型
# ============================================================

class TinyGPT(nn.Module):
    def __init__(self, vocab_size, d_model=384, n_heads=6, n_layers=6, max_len=256, dropout=0.1):
        super().__init__()
        self.token_embedding = nn.Embedding(vocab_size, d_model)
        self.position_embedding = nn.Embedding(max_len, d_model)
        self.dropout = nn.Dropout(dropout)

        decoder_layer = nn.TransformerDecoderLayer(
            d_model=d_model, nhead=n_heads, dim_feedforward=d_model * 4,
            dropout=dropout, activation='gelu', batch_first=True, norm_first=True
        )
        self.transformer = nn.TransformerDecoder(decoder_layer, num_layers=n_layers)
        self.ln_f = nn.LayerNorm(d_model)
        self.lm_head = nn.Linear(d_model, vocab_size, bias=False)

        self.max_len = max_len
        self.d_model = d_model

    def forward(self, input_ids):
        B, T = input_ids.shape
        assert T <= self.max_len, f"Sequence length {T} exceeds max_len {self.max_len}"

        pos = torch.arange(0, T, device=input_ids.device).unsqueeze(0)
        tok_emb = self.token_embedding(input_ids)
        pos_emb = self.position_embedding(pos)
        x = self.dropout(tok_emb + pos_emb)

        causal_mask = nn.Transformer.generate_square_subsequent_mask(T, device=input_ids.device)
        x = self.transformer(x, x, tgt_mask=causal_mask, tgt_is_causal=True)
        x = self.ln_f(x)
        logits = self.lm_head(x)
        return logits

    @torch.no_grad()
    def generate(self, input_ids, max_new_tokens=128, temperature=0.8, top_k=50):
        self.eval()
        for _ in range(max_new_tokens):
            if input_ids.shape[1] > self.max_len:
                input_ids = input_ids[:, -self.max_len:]
            logits = self.forward(input_ids)
            logits = logits[:, -1, :] / temperature
            if top_k > 0:
                v, _ = torch.topk(logits, min(top_k, logits.size(-1)))
                logits[logits < v[:, [-1]]] = float('-inf')
            probs = torch.softmax(logits, dim=-1)
            next_token = torch.multinomial(probs, num_samples=1)
            input_ids = torch.cat([input_ids, next_token], dim=1)
        self.train()
        return input_ids

# ============================================================
# 4. 数据集
# ============================================================

class ChatDataset(Dataset):
    def __init__(self, conversations, tokenizer, max_len=128):
        self.tokenizer = tokenizer
        self.max_len = max_len
        self.data = []

        bos_id = tokenizer.char_to_id[tokenizer.bos_token]
        eos_id = tokenizer.char_to_id[tokenizer.eos_token]
        sep_id = tokenizer.char_to_id[tokenizer.sep_token]
        pad_id = tokenizer.char_to_id[tokenizer.pad_token]

        for q, a in conversations:
            text = tokenizer.bos_token + q + tokenizer.sep_token + a + tokenizer.eos_token
            ids = tokenizer.encode(text)
            if len(ids) > max_len:
                ids = ids[:max_len-1] + [eos_id]
            self.data.append(ids)

    def __len__(self):
        return len(self.data)

    def __getitem__(self, idx):
        ids = self.data[idx]
        x = torch.tensor(ids[:-1], dtype=torch.long)
        y = torch.tensor(ids[1:], dtype=torch.long)
        return x, y

def collate_fn(batch):
    pad_id = 0
    xs, ys = zip(*batch)
    max_len = max(x.size(0) for x in xs)
    x_padded = torch.full((len(xs), max_len), pad_id, dtype=torch.long)
    y_padded = torch.full((len(ys), max_len), pad_id, dtype=torch.long)
    mask = torch.zeros((len(xs), max_len), dtype=torch.bool)
    for i, (x, y) in enumerate(zip(xs, ys)):
        L = x.size(0)
        x_padded[i, :L] = x
        y_padded[i, :L] = y
        mask[i, :L] = True
    return x_padded, y_padded, mask

# ============================================================
# 5. 训练
# ============================================================

def train():
    device = torch.device("cuda" if torch.cuda.is_available() else "cpu")
    print(f"使用设备: {device}")

    # 准备 tokenizer
    all_texts = [q + "<SEP>" + a for q, a in CONVERSATIONS]
    tokenizer = CharTokenizer()
    tokenizer.fit(all_texts)
    print(f"词汇表大小: {tokenizer.vocab_size}")

    # 数据集
    dataset = ChatDataset(CONVERSATIONS, tokenizer, max_len=128)
    dataloader = DataLoader(dataset, batch_size=16, shuffle=True, collate_fn=collate_fn)
    print(f"训练样本数: {len(dataset)}")

    # 模型
    model = TinyGPT(
        vocab_size=tokenizer.vocab_size,
        d_model=256,
        n_heads=4,
        n_layers=4,
        max_len=128,
        dropout=0.1
    ).to(device)

    total_params = sum(p.numel() for p in model.parameters())
    print(f"模型参数量: {total_params:,}")

    # 训练配置
    optimizer = torch.optim.AdamW(model.parameters(), lr=5e-4, weight_decay=0.01)
    scheduler = torch.optim.lr_scheduler.CosineAnnealingLR(optimizer, T_max=200)
    criterion = nn.CrossEntropyLoss(ignore_index=0)  # pad_id=0

    num_epochs = 200
    print_every = 20

    print("\n开始训练...")
    for epoch in range(num_epochs):
        model.train()
        total_loss = 0
        total_tokens = 0

        for x, y, mask in dataloader:
            x, y, mask = x.to(device), y.to(device), mask.to(device)
            logits = model(x)
            loss = criterion(logits[mask], y[mask])
            optimizer.zero_grad()
            loss.backward()
            torch.nn.utils.clip_grad_norm_(model.parameters(), 1.0)
            optimizer.step()
            total_loss += loss.item() * mask.sum().item()
            total_tokens += mask.sum().item()

        scheduler.step()
        avg_loss = total_loss / max(total_tokens, 1)

        if (epoch + 1) % print_every == 0:
            print(f"Epoch {epoch+1}/{num_epochs}, Loss: {avg_loss:.4f}, LR: {scheduler.get_last_lr()[0]:.6f}")

    print("\n训练完成！")

    # 保存模型
    save_dir = "/workspace/chat_model"
    os.makedirs(save_dir, exist_ok=True)

    # 保存模型权重
    torch.save({
        'model_state_dict': model.state_dict(),
        'vocab': tokenizer.get_vocab(),
        'char_to_id': tokenizer.char_to_id,
        'id_to_char': tokenizer.id_to_char,
        'vocab_size': tokenizer.vocab_size,
        'config': {
            'd_model': 256,
            'n_heads': 4,
            'n_layers': 4,
            'max_len': 128,
            'dropout': 0.1,
        }
    }, os.path.join(save_dir, "model.pt"))

    # 保存 HuggingFace 格式
    save_hf_format(model, tokenizer, save_dir)

    print(f"模型已保存到 {save_dir}")
    return model, tokenizer

def save_hf_format(model, tokenizer, save_dir):
    """保存为 HuggingFace 兼容格式"""
    from transformers import PretrainedConfig, PreTrainedModel

    # 配置
    config = PretrainedConfig(
        vocab_size=tokenizer.vocab_size,
        hidden_size=256,
        num_hidden_layers=4,
        num_attention_heads=4,
        max_position_embeddings=128,
        hidden_dropout_prob=0.1,
        model_type="tiny_gpt",
    )
    config.save_pretrained(save_dir)

    # 权重
    torch.save(model.state_dict(), os.path.join(save_dir, "pytorch_model.bin"))

    # tokenizer 文件
    with open(os.path.join(save_dir, "tokenizer.json"), "w") as f:
        json.dump({
            "vocab": tokenizer.char_to_id,
            "id_to_char": tokenizer.id_to_char,
            "bos_token": tokenizer.bos_token,
            "eos_token": tokenizer.eos_token,
            "pad_token": tokenizer.pad_token,
            "unk_token": tokenizer.unk_token,
            "sep_token": tokenizer.sep_token,
        }, f, ensure_ascii=False, indent=2)

    # 特殊 tokens 映射
    with open(os.path.join(save_dir, "special_tokens_map.json"), "w") as f:
        json.dump({
            "bos_token": tokenizer.bos_token,
            "eos_token": tokenizer.eos_token,
            "pad_token": tokenizer.pad_token,
            "unk_token": tokenizer.unk_token,
            "sep_token": tokenizer.sep_token,
        }, f, ensure_ascii=False, indent=2)

# ============================================================
# 6. 测试对话
# ============================================================

def chat(model_path, max_new_tokens=100):
    device = torch.device("cuda" if torch.cuda.is_available() else "cpu")

    checkpoint = torch.load(model_path, map_location=device, weights_only=False)

    tokenizer = CharTokenizer()
    tokenizer.char_to_id = checkpoint['char_to_id']
    tokenizer.id_to_char = checkpoint['id_to_char']
    tokenizer.vocab_size = checkpoint['vocab_size']

    config = checkpoint['config']
    model = TinyGPT(
        vocab_size=tokenizer.vocab_size,
        d_model=config['d_model'],
        n_heads=config['n_heads'],
        n_layers=config['n_layers'],
        max_len=config['max_len'],
        dropout=0.0
    ).to(device)
    model.load_state_dict(checkpoint['model_state_dict'])
    model.eval()

    print("\n" + "=" * 50)
    print("模型已加载！输入 'quit' 退出聊天")
    print("=" * 50)

    while True:
        user_input = input("\n你: ").strip()
        if user_input.lower() == 'quit':
            print("再见！")
            break

        prompt = tokenizer.bos_token + user_input + tokenizer.sep_token
        input_ids = torch.tensor([tokenizer.encode(prompt)], device=device)

        output_ids = model.generate(input_ids, max_new_tokens=max_new_tokens, temperature=0.8)
        output_text = tokenizer.decode(output_ids[0].tolist())

        # 提取回复部分
        sep_pos = output_text.find(tokenizer.sep_token)
        if sep_pos != -1:
            reply = output_text[sep_pos + len(tokenizer.sep_token):]
        else:
            reply = output_text[len(prompt):]

        # 截断到 EOS
        eos_pos = reply.find(tokenizer.eos_token)
        if eos_pos != -1:
            reply = reply[:eos_pos]

        print(f"模型: {reply}")

if __name__ == "__main__":
    import sys
    if len(sys.argv) > 1 and sys.argv[1] == "chat":
        model_path = sys.argv[2] if len(sys.argv) > 2 else "/workspace/chat_model/model.pt"
        chat(model_path)
    else:
        model, tokenizer = train()
        # 训练后自动测试
        print("\n\n=== 训练完成，测试对话 ===")
        device = torch.device("cpu")
        model.eval()
        test_questions = ["你好", "你是谁", "讲个笑话", "谢谢"]
        for q in test_questions:
            prompt = tokenizer.bos_token + q + tokenizer.sep_token
            input_ids = torch.tensor([tokenizer.encode(prompt)], device=device)
            output_ids = model.generate(input_ids, max_new_tokens=80, temperature=0.8)
            output_text = tokenizer.decode(output_ids[0].tolist())
            sep_pos = output_text.find(tokenizer.sep_token)
            reply = output_text[sep_pos + len(tokenizer.sep_token):] if sep_pos != -1 else output_text
            eos_pos = reply.find(tokenizer.eos_token)
            if eos_pos != -1:
                reply = reply[:eos_pos]
            print(f"\n你: {q}")
            print(f"模型: {reply}")