# 月度列表的交互用纯 Kotlin reducer

月度列表的交互状态（左滑展开、选择态、待确认删除）用不变值 `MonthListState` 加纯函数
`reduceMonthList` 表达，而不是 Compose 原生状态或自持状态的 ViewModel。
原因：`src/test` 只有 junit（没有 robolectric / compose-ui-test），纯 Kotlin 才能让这些规则直接跑在
JVM 上；代价是 `HomeScreen` 要自己持一份 state 并 `dispatch`，不如就地改 `remember` 顺手。

## Considered Options

- **Compose 原生状态**：写法最顺手，但规则只能靠模拟器 + 手点验证，而这里正是连续三轮改动的地方。
- **自持状态的 ViewModel**：手感接近 Compose 习惯，但变更不再是纯函数，测试要读 `machine.state`，
  Compose 与它之间还多一层绑定。
