# Changelog

<!--
「## <バージョン>」の節が、そのバージョンの更新履歴として Modrinth・CurseForge・GitHub Releases に
公開されます（.github/workflows/publish.yml）。見出しは gradle.properties の mod_version と同じ文字列に
してください。リリースするときは「## Unreleased」をそのバージョンに書き換えます。
1.21.1-1.2.3-hotfix2 までの履歴は Modrinth・CurseForge の各バージョンのページにあります。
-->

## 1.21.1-1.2.5

- Fixed ammo disappearing when it is returned to a Wireless Ammo Box (unloading a gun in TaCZ 1.2.0+, or filling the box from an Ammo Storage block). Returned ammo is now inserted into the linked ME network; anything the network cannot accept is dropped at the player's position.
- Fixed a possible crash on clients connected to a dedicated server when the Wireless Ammo Box updates its ammo count.
- Now built against the official TaCZ release for NeoForge 1.21.1 (TaCZ 1.2.0-hotfix2). The unofficial TaCZ NeoForge port has been archived by its author, so the official TaCZ is now the recommended dependency. The required TaCZ version range is unchanged (1.1.8 or later), so the unofficial port is not blocked, but it is no longer tested.


## 1.21.1-1.2.4

- Fixed a crash with AE Infinity Booster 2.x ([#13](https://github.com/nanaios/applied_ammo_box/issues/13))
- Fixed Wireless Ammo Box not being craftable with a previously used diamond ammo box ([#14](https://github.com/nanaios/applied_ammo_box/issues/14))
