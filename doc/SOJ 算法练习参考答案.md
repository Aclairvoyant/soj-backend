# SOJ 算法练习参考答案

三张题单，每张 3 道题。每道题附解法、复杂度和可直接提交的 Python 3 代码。站内通过题目后，也能在「参考答案」标签页查看。 [打开 SOJ 题单训练](http://127.0.0.1:8080/problemSets)

## 算法练习 · 基础热身（简单）

### 1. 台账的最高结余

[打开题目](http://127.0.0.1:8080/view/question/1)

#### 解题思路

初始结余既是当前值，也是最高值。每处理一笔变动，更新当前结余，再与最高值比较。这样扫描结束时已覆盖所有候选时刻，包括初始时刻。

#### 复杂度

时间 O(n)。参考代码批量读取输入，占用 O(n) 空间，扫描只需 O(1) 额外状态。

#### Python 3 参考代码

```python
import sys

numbers = iter(map(int, sys.stdin.buffer.read().split()))
n, balance = next(numbers), next(numbers)
best = balance
for _ in range(n):
    balance += next(numbers)
    best = max(best, balance)
print(best)
```

### 2. 灯带最长常亮段

[打开题目](http://127.0.0.1:8080/view/question/2)

#### 解题思路

逐个读取字符。遇到 1 就把当前连续长度加一，并更新历史最大值。遇到 0 就把当前长度清零。每个亮灯段都会在扫描到它的末尾时被完整记录。

#### 复杂度

时间 O(n)。输入字符串占用 O(n) 空间，扫描只需 O(1) 额外状态。

#### Python 3 参考代码

```python
import sys

sys.stdin.readline()
lights = sys.stdin.readline().strip()
current = best = 0
for light in lights:
    if light == "1":
        current += 1
        best = max(best, current)
    else:
        current = 0
print(best)
```

### 3. 窗口客流查询

[打开题目](http://127.0.0.1:8080/view/question/3)

#### 解题思路

令 prefix[i] 表示前 i 个时段的进站人数之和，prefix[0] 为 0。查询 [l, r] 时，用 prefix[r] 减去 prefix[l - 1]，恰好删掉 l 之前的所有时段。

#### 复杂度

时间 O(n + q)。参考代码逐行读取并输出查询结果，前缀和占用 O(n) 空间。

#### Python 3 参考代码

```python
import sys

read = sys.stdin.buffer.readline
n, q = map(int, read().split())
prefix = [0]
for count in map(int, read().split()):
    prefix.append(prefix[-1] + count)
for _ in range(q):
    left, right = map(int, read().split())
    print(prefix[right] - prefix[left - 1])
```

## 算法练习 · 进阶方法（中等）

### 1. 潮位偏差恰好达标

[打开题目](http://127.0.0.1:8080/view/question/4)

#### 解题思路

当前前缀和为 s 时，以当前位置结尾的达标区间，恰好对应此前值为 s - k 的前缀。用哈希表记录已出现的前缀和及其次数。

先放入一次前缀和 0，以计入从第一个位置开始的区间。每一步先查询 s - k 的出现次数，再记录 s，保证只数非空区间。

#### 复杂度

期望时间 O(n)，空间 O(n)。

#### Python 3 参考代码

```python
import sys

numbers = iter(map(int, sys.stdin.buffer.read().split()))
n, target = next(numbers), next(numbers)
frequency = {0: 1}
prefix = total = 0
for _ in range(n):
    prefix += next(numbers)
    total += frequency.get(prefix - target, 0)
    frequency[prefix] = frequency.get(prefix, 0) + 1
print(total)
```

### 2. 连续派送分箱

[打开题目](http://127.0.0.1:8080/view/question/5)

#### 解题思路

二分最重箱子允许的重量上限 C，搜索区间从最重单件到所有包裹的总重。对固定的 C，从左到右尽量往当前箱子装，下一件放不下时才开新箱。每次取最远可达的分割点，因此这种贪心用的箱子最少。

如果贪心只用了少于 m 个箱子，继续拆分若干连续段即可补足。包裹重量非负，拆分不会提高最大重量，且 m ≤ n 保证能拆到 m 段。因此用箱数不超过 m 就判定 C 可行。

#### 复杂度

令 W 为总重，时间 O(n log(W + 2))，空间 O(n)。

#### Python 3 参考代码

```python
import sys

n, boxes = map(int, sys.stdin.buffer.readline().split())
weights = list(map(int, sys.stdin.buffer.readline().split()))
low, high = max(weights), sum(weights)
while low < high:
    cap = (low + high) // 2
    used, load = 1, 0
    for weight in weights:
        if load + weight > cap:
            used += 1
            load = 0
        load += weight
    if used <= boxes:
        high = cap
    else:
        low = cap + 1
print(low)
```

### 3. 夜间接驳地图

[打开题目](http://127.0.0.1:8080/view/question/6)

#### 解题思路

把所有发车点以距离 0 同时放进同一个 BFS 队列。队列按距离从小到大扩展，所以某个格子首次入队时的距离，就是它到最近发车点的最短路。

扫描乘客点的距离。存在未访问的乘客点就输出 -1，否则输出最大距离。

#### 复杂度

时间和空间均为 O(h × w)。

#### Python 3 参考代码

```python
from collections import deque
import sys

read = sys.stdin.buffer.readline
rows, cols = map(int, read().split())
grid = [read().strip().decode() for _ in range(rows)]
distance = [[-1] * cols for _ in range(rows)]
queue, targets = deque(), []

for row in range(rows):
    for col in range(cols):
        if grid[row][col] == "S":
            distance[row][col] = 0
            queue.append((row, col))
        elif grid[row][col] == "T":
            targets.append((row, col))

while queue:
    row, col = queue.popleft()
    for dr, dc in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        nr, nc = row + dr, col + dc
        if (0 <= nr < rows and 0 <= nc < cols
                and grid[nr][nc] != "#" and distance[nr][nc] == -1):
            distance[nr][nc] = distance[row][col] + 1
            queue.append((nr, nc))

times = [distance[row][col] for row, col in targets]
print(-1 if -1 in times else max(times))
```

## 算法练习 · 综合挑战（困难）

### 1. 巡检片段的最大异或

[打开题目](http://127.0.0.1:8080/view/question/7)

#### 解题思路

令 prefix[i] 为前 i 个数的异或，prefix[0] = 0。以第 i 个数结尾的合法片段，对应的左端前缀下标 j 落在 [i - R, i - L]，片段异或值为 prefix[i] XOR prefix[j]。

枚举 i，用带计数的二进制字典树维护这个窗口。每步加入 prefix[i - L]，移除刚离开窗口的 prefix[i - R - 1]。查询时从高位向低位优先走与 prefix[i] 当前位相反的分支，让更高位的异或结果尽可能为 1。节点计数为 0 时，代表该分支已经没有可选前缀。计数也允许值相同的多个前缀同时存在。

#### 复杂度

B 为整数位数（本题 B = 20），时间 O(nB)，空间 O(nB)。

#### Python 3 参考代码

```python
from array import array
import sys

n, shortest, longest = map(int, sys.stdin.buffer.readline().split())
prefix = [0]
for value in map(int, sys.stdin.buffer.readline().split()):
    prefix.append(prefix[-1] ^ value)

children = (array("i", [-1]), array("i", [-1]))
counts = array("i", [0])

def change(value, delta):
    node = 0
    for shift in range(19, -1, -1):
        bit = (value >> shift) & 1
        child = children[bit][node]
        if child == -1:
            child = len(counts)
            children[bit][node] = child
            children[0].append(-1)
            children[1].append(-1)
            counts.append(0)
        counts[child] += delta
        node = child

def best_xor(value):
    node = result = 0
    for shift in range(19, -1, -1):
        bit = (value >> shift) & 1
        opposite = children[bit ^ 1][node]
        if opposite != -1 and counts[opposite] > 0:
            result |= 1 << shift
            node = opposite
        else:
            node = children[bit][node]
    return result

answer = 0
for end in range(shortest, n + 1):
    change(prefix[end - shortest], 1)
    expired = end - longest - 1
    if expired >= 0:
        change(prefix[expired], -1)
    answer = max(answer, best_xor(prefix[end]))
print(answer)
```

### 2. 路网的临时通行

[打开题目](http://127.0.0.1:8080/view/question/8)

#### 解题思路

先离线读入操作，找出每条道路的每一次开放区间 [开启时刻, 关闭时刻)。一直开放的道路把区间右端设为 q。用时间线段树将每个区间拆成 O(log q) 个完整节点，并把道路存到对应节点。

按从左到右的顺序遍历线段树。进入节点时合并该节点存放的道路，抵达叶子时，祖先和当前节点合起来正好包含该时刻开放的道路。离开节点时，把本次进入后发生的合并全部撤销。并查集按大小合并并记录修改，使单次撤销为 O(1)，根查找为 O(log n)。查找时保持父指针原样，回滚只需还原合并记录。

#### 复杂度

时间 O(q log(q + 1) log n)，空间 O(n + q log(q + 1))。

#### Python 3 参考代码

```python
import sys

read = sys.stdin.buffer.readline
n, q = map(int, read().split())
leaf_count = 1 << (q - 1).bit_length()
intervals = [[] for _ in range(2 * leaf_count)]
queries = [None] * q
opened = {}

def store(start, end, edge):
    left, right = start + leaf_count, end + leaf_count
    while left < right:
        if left & 1:
            intervals[left].append(edge)
            left += 1
        if right & 1:
            right -= 1
            intervals[right].append(edge)
        left //= 2
        right //= 2

for moment in range(q):
    operation, first, second = read().split()
    u, v = int(first), int(second)
    edge = (u, v) if u < v else (v, u)
    if operation == b"+":
        opened[edge] = moment
    elif operation == b"-":
        store(opened.pop(edge), moment, edge)
    else:
        queries[moment] = edge
for edge, start in opened.items():
    store(start, q, edge)

parent = list(range(n + 1))
size = [1] * (n + 1)
history = []
output = []

def root(vertex):
    while parent[vertex] != vertex:
        vertex = parent[vertex]
    return vertex

def visit(node):
    checkpoint = len(history)
    for u, v in intervals[node]:
        a, b = root(u), root(v)
        if a == b:
            continue
        if size[a] < size[b]:
            a, b = b, a
        parent[b] = a
        size[a] += size[b]
        history.append((a, b))

    if node < leaf_count:
        visit(2 * node)
        visit(2 * node + 1)
    else:
        moment = node - leaf_count
        if moment < q and queries[moment] is not None:
            u, v = queries[moment]
            output.append("YES" if root(u) == root(v) else "NO")

    while len(history) > checkpoint:
        a, b = history.pop()
        size[a] -= size[b]
        parent[b] = b

visit(1)
print("\n".join(output))
```

### 3. 门牌号筛查

[打开题目](http://127.0.0.1:8080/view/question/9)

#### 解题思路

令 F(X) 表示不超过 X 的合格号码数，答案为 F(R) - F(L - 1)。按十进制数位从高到低构造号码。状态记录当前位置、上一个有效数位、当前数位和对 K 的余数，以及当前前缀是否仍与 X 相同。

用 -1 表示有效数字还未开始。此时填入 0 仍保留 -1，前导零便不会参与相邻比较。号码开始后，若当前位与上一位相同就跳过。填完所有位后，余数为 0 的状态计一次。始终未开始的路径对应号码 0。

#### 复杂度

D 为 R 的十进制位数，时间 O(D × K × 10²)，空间 O(D × K × 10)。

#### Python 3 参考代码

```python
from functools import lru_cache
import sys

left, right, divisor = map(int, sys.stdin.buffer.readline().split())

def count_at_most(bound):
    if bound < 0:
        return 0
    digits = [int(digit) for digit in str(bound)]

    @lru_cache(maxsize=None)
    def count(position, previous, remainder, tight):
        if position == len(digits):
            return int(remainder == 0)

        limit = digits[position] if tight else 9
        total = 0
        for digit in range(limit + 1):
            if digit == previous:
                continue
            next_previous = -1 if previous == -1 and digit == 0 else digit
            total += count(position + 1, next_previous,
                           (remainder + digit) % divisor,
                           tight and digit == limit)
        return total

    return count(0, -1, 0, True)

print(count_at_most(right) - count_at_most(left - 1))
```
