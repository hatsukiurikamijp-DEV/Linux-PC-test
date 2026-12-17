// UrikamiOS — thanh tác vụ kiểu Windows 10.
var unit=(typeof gridUnit!=="undefined")?gridUnit:18;
var panel=new Panel();panel.location="bottom";panel.height=2*Math.round(unit*2.6/2);
var start=panel.addWidget("org.kde.plasma.kickoff");
try{start.currentConfigGroup=["General"];start.writeConfig("icon","urikami-start");}catch(e){}
panel.addWidget("org.kde.plasma.icontasks");panel.addWidget("org.kde.plasma.marginsseparator");
panel.addWidget("org.kde.plasma.systemtray");
var clock=panel.addWidget("org.kde.plasma.digitalclock");
try{clock.currentConfigGroup=["Appearance"];clock.writeConfig("showDate",true);}catch(e){}
panel.addWidget("org.kde.plasma.showdesktop");
