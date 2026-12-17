// MikuOS — thanh dock nổi ở giữa phía dưới, nút Start hình sóng âm.
var unit = (typeof gridUnit !== "undefined") ? gridUnit : 18;
var panel = new Panel();
panel.location = "bottom";
panel.alignment = "center";
panel.height = 2 * Math.round(unit * 3.0 / 2);
try { panel.floating = true; } catch (e) {}
try { panel.lengthMode = "fit"; } catch (e) {}
var start = panel.addWidget("org.kde.plasma.kickoff");
try { start.currentConfigGroup=["General"]; start.writeConfig("icon","mikuos-start"); } catch (e) {}
panel.addWidget("org.kde.plasma.icontasks");
panel.addWidget("org.kde.plasma.marginsseparator");
panel.addWidget("org.kde.plasma.systemtray");
panel.addWidget("org.kde.plasma.digitalclock");
