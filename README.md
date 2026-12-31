[English](README.en.md)

# SettingsLocker

![image](common/src/main/resources/logo.png)

クライアントのキー設定とオプションをサーバー側で指定できる MOD。

- Minecraft 1.21.11(Forge / Fabric / NeoForge)
- サーバーとクライアントの両方に必要
- Fabric 版の前提: [Fabric API](https://modrinth.com/mod/fabric-api) 0.139.5+1.21.11 以降(必須)

## 動作

- サーバーに参加すると設定が反映される
- 退出時と解除時に戻すのは、サーバーが実際に書き換えた設定だけ。自分で変えた他の設定はそのまま残る
- 固定されたボタン・スライダー・キー設定は操作できない。「すべてリセット」などで外れても元に戻る
- ボタンを右クリックすると、設定のパスがクリップボードにコピーされる
- `key.debugF3+G`(チャンク境界)は、`active: false` に `value` を足すと、表示・非表示に固定できる
- `options.narrator` / `options.fullscreen` を固定すると、Ctrl+B / F11 も効かない
- 他の MOD が追加したキーは固定できる。追加されたオプションは有効・無効の切り替えだけ
- Fabric では、この MOD がないクライアントは参加できない

## 1.21.11 での違い

以前の版の設定ファイルは、そのまま使える。

- `options.graphics`(fast / fancy / fabulous): 分割された「透けた葉」「天気の描画距離」「ビネット」「半透明の改善」の 4 項目に反映する。描画プリセットは固定中は操作できず、表示は Custom になる(退出時に戻る)
- `options.graphics.preset`: 操作禁止のみ(値の固定は不可)
- `options.invertMouse`: 上下の反転(`options.invertMouseY`)に反映する
- `key.debugF3` を固定すると、デバッグオプションで「常に表示」にした項目も隠れる

## 設定ファイル(`config/settingslocker.yml`)

- サーバーの初回起動時に作られる

```yaml
path:
  unlock: <true/false>  # false: 変更できなくする
  key: "<キー>"          # 割り当てるキー(unlock: false のとき)
  value: <値>            # 固定する値(unlock: false のとき)
  active: <true/false>  # false: 機能を無効にする(F3+C / G / I、この MOD のメッセージ)
```

## コマンド(権限レベル 2)

- `/locksettings <targets> <unlock|key|value|active> <path> <value>` — 指定したプレイヤーだけ変更(一時的。再参加で元に戻る)
- `/locksettings config set <category> <path> <value>` — 全員と、後から参加する人の設定を変更
- `/locksettings config get <path>` — 現在の設定を表示
- `/locksettings config reload` — ファイルを読み直して全員に反映
- `/locksettings config save` — 現在の設定をファイルに保存(保存しないと再起動で消える)

## 使用例

```yaml
# 一人称視点を強制
key.togglePerspective:
  unlock: false
  key: "Unknown"
  cameraType: "FIRST_PERSON"
# 明るさを 1000% にする
options.gamma:
  unlock: false
  value: 10
# 当たり判定表示(F3+B)を使えなくする
key.debugF3+B:
  unlock: false
  value: false
# デバッグ画面(F3)を使えなくする
key.debugF3:
  unlock: false
  value: false
# チャット表示: full(表示) / system(コマンドのみ) / hidden(非表示。発言もコマンドも送れなくなる)
options.chat.visibility:
  unlock: false
  value: hidden
# チャット欄に入力できなくする
chat.editBox:
  unlock: false
# OptiFine のズームキーを無効化
of.key.zoom:
  unlock: false
  key: "Unknown"
# この MOD のメッセージを出さない(参加時 / 制限時)
settingslocker.joinMessage:
  active: false
settingslocker.restrictedMessage:
  active: false
```

## 謝辞

- 一部の実装は [ClouserSettingsLocker](https://github.com/Mortimer-Kerman/ClouserSettingsLocker) を参考にしています
