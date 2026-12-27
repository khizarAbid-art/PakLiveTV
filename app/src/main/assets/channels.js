// Channel list. To add one: copy a line and change it.
// yt  = the channel's YouTube handle (the part after @ on its YouTube page).
// eps = true: not a live stream; plays the channel's full drama episodes, newest upload first.
//       Only videos named "Episode" or "Ep" count. Teasers, promos, scenes and shorts are left out.
// any = true: do not look for the word "Episode" (for films).
// alt = true: live when they are on air, otherwise their latest videos.
// min = skip videos shorter than this many minutes (20 if not given). tag = what the videos are called.
//       (A channel ID starting with UC works too.)
// web = the broadcaster's own live page; if it will not play, the episodes play instead (noeps = no episodes).
// backup = the broadcaster's own live page, used when the YouTube stream will not play.
var CHANNELS = [
  { cat: "Entertainment", items: [
    { en: "ARY Digital", ur: "اے آر وائی", yt: "ARYDigitalasia", backup: "https://live.arydigital.tv/" },
    { en: "ARY Zindagi", ur: "اے آر وائی زندگی", yt: "UCVswAdjz8Ho0y24eVarY5wg", web: "https://live.aryzindagi.tv/pk/" },
    { en: "Geo Entertainment", ur: "ہر پل جیو", yt: "HarPalGeoOfficial", web: "https://harpalgeo.tv/live" },
    { en: "Hum TV", ur: "ہم ٹی وی", yt: "HUMTV", eps: true },
    { en: "Express TV", ur: "ایکسپریس", yt: "ExpressEntertainment", eps: true },
    { en: "TV One", ur: "ٹی وی ون", yt: "TVONE-PK", alt: true },
    { en: "Aaj Entertainment", ur: "آج انٹرٹینمنٹ", yt: "AajEntertainment", eps: true },
    { en: "PTV Home", ur: "پی ٹی وی ہوم", yt: "PTVHomeEntertainment", eps: true },
    { en: "Hum Classics", ur: "ہم کلاسکس", yt: "HUMTVClassics", eps: true },
    { en: "Hum Telefilms", ur: "ہم ٹیلی فلمز", yt: "HUMTVTelefilms", eps: true, any: true, min: 35, tag: "Telefilms" },
    { en: "Hum Comedy", ur: "ہم کامیڈی", yt: "HUMComedy", eps: true, min: 15 },
    { en: "ARY Musik", ur: "اے آر وائی میوزک", yt: "arymusik", web: "https://live.arymusik.tv/", noeps: true }
  ]},
  { cat: "News", items: [
    { en: "Geo News", ur: "جیو نیوز", yt: "geonews" },
    { en: "ARY News", ur: "اے آر وائی نیوز", yt: "ArynewsTvofficial" },
    { en: "Samaa TV", ur: "سماء", yt: "Samaatv" },
    { en: "Dunya News", ur: "دنیا نیوز", yt: "DunyanewsOfficial" },
    { en: "Express News", ur: "ایکسپریس نیوز", yt: "ExpressNewspkofficial" },
    { en: "92 News", ur: "۹۲ نیوز", yt: "92newshdTv" },
    { en: "Hum News", ur: "ہم نیوز", yt: "HUMNewsPakistan" },
    { en: "GNN", ur: "جی این این", yt: "gnnhdofficial" },
    { en: "Aaj News", ur: "آج نیوز", yt: "aajtvofficial" },
    { en: "Dawn News", ur: "ڈان نیوز", yt: "dawnnewspakistan" },
    { en: "BOL News", ur: "بول نیوز", yt: "BOLNewsofficial" },
    { en: "24 News", ur: "۲۴ نیوز", yt: "24NewsHD" },
    { en: "PTV News", ur: "پی ٹی وی نیوز", yt: "PTVNewsOfficial" },
    { en: "Pakistan TV", ur: "پاکستان ٹی وی", yt: "pakistantvglobal" },
    { en: "Public News", ur: "پبلک نیوز", yt: "PublicNewsPK" },
    { en: "Suno News", ur: "سنو نیوز", yt: "SUNONewsHD" },
    { en: "GTV News", ur: "جی ٹی وی نیوز", yt: "GTVNewsHD" },
    { en: "Lahore News", ur: "لاہور نیوز", yt: "LahoreNewsOfficial" }
  ]},
  { cat: "International news", items: [
    { en: "BBC Urdu", ur: "بی بی سی اردو", yt: "BBCUrdu", alt: true, min: 2, tag: "Latest videos" },
    { en: "Al Jazeera English", ur: "الجزیرہ", yt: "aljazeeraenglish" },
    { en: "CNN Headlines", ur: "سی این این", yt: "CNN" },
    { en: "France 24", ur: "فرانس ۲۴", yt: "France24_en" },
    { en: "DW News", ur: "ڈی ڈبلیو", yt: "dwnews" },
    { en: "TRT World", ur: "ٹی آر ٹی ورلڈ", yt: "trtworld" }
  ]},
  { cat: "Sports", items: [
    { en: "Geo Super", ur: "جیو سپر", yt: "GeoSuper", alt: true, min: 2, tag: "Latest videos" },
    { en: "Myco Sports", ur: "مائیکو اسپورٹس", yt: "mycosportsglobal", alt: true, min: 2, tag: "Latest videos" },
    { en: "talkSPORT", ur: "ٹاک اسپورٹ", yt: "talkSPORT" }
  ]},
  { cat: "Movies", items: [
    { en: "MovieSphere Action", ur: "ایکشن فلمیں", yt: "MovieSphere-Action", eps: true, min: 50, tag: "Full movies" },
    { en: "Sci-Fi Central", ur: "سائنس فکشن", yt: "Sci-FiCentral", eps: true, min: 50, tag: "Full movies" },
    { en: "Popcornflix", ur: "پاپ کارن فلکس", yt: "Popcornflix", eps: true, min: 50, tag: "Full movies" },
    { en: "English Movies HD", ur: "انگریزی فلمیں", yt: "Full-Movies-English", eps: true, min: 50, tag: "Full movies" }
  ]},
  { cat: "Cartoons", items: [
    { en: "Kids Land Urdu", ur: "غلام رسول", yt: "KidsLandOfficial", eps: true, min: 3, tag: "Cartoons" },
    { en: "Kids Madani", ur: "کڈز مدنی چینل", yt: "KidsMadaniChannel", alt: true, min: 3, tag: "Cartoons" },
    { en: "Wow Kidz Urdu", ur: "واؤ کڈز اردو", yt: "WowKidzUrdu", eps: true, min: 3, tag: "Cartoons" },
    { en: "Kids Planet Urdu", ur: "کڈز پلینٹ اردو", yt: "KidsPlanetUrdu", eps: true, min: 3, tag: "Cartoons" },
    { en: "We Bare Bears", ur: "وی بیئر بیئرز", yt: "WeBareBearsHindi", eps: true, min: 3, tag: "Cartoons" },
    { en: "WB Kids", ur: "ٹام اینڈ جیری", yt: "wbkids", alt: true, min: 3, tag: "Cartoons" },
    { en: "Boomerang", ur: "بومرینگ", yt: "BoomerangUK", alt: true, min: 3, tag: "Cartoons" },
    { en: "Disney Kids", ur: "ڈزنی کڈز", yt: "disneykids", alt: true, min: 3, tag: "Cartoons" },
    { en: "Bluey", ur: "بلوئی", yt: "BlueyOfficialChannel", alt: true, min: 3, tag: "Cartoons" },
    { en: "PAW Patrol", ur: "پا پیٹرول", yt: "PAWPatrolOfficial", alt: true, min: 3, tag: "Cartoons" },
    { en: "Cartoonito", ur: "کارٹونیٹو", yt: "cartoonito", alt: true, min: 3, tag: "Cartoons" },
    { en: "Gumball", ur: "گمبال", yt: "WorldOfGumballofficial", alt: true, min: 3, tag: "Cartoons" }
  ]},
  { cat: "Islamic", items: [
    { en: "ARY Qtv", ur: "کیو ٹی وی", yt: "ARYQtvofficial" },
    { en: "Paigham TV", ur: "پیغام ٹی وی", yt: "paighamlive" },
    { en: "Madani English", ur: "مدنی چینل", yt: "MadaniChannelEnglishLive" }
  ]},
  // These open the app if it is on the TV, or its Play Store page if not.
  { cat: "More live channels in official apps", items: [
    { en: "SHOQ", ur: "شوق", store: "SHOQ" },
    { en: "Tamasha", ur: "تماشا", store: "Tamasha" },
    { en: "Tapmad", ur: "ٹیپ میڈ", store: "tapmad" },
    { en: "Myco", ur: "مائیکو", store: "myco" },
    { en: "HBO Max", ur: "ایچ بی او میکس", store: "HBO Max" }
  ]}
];
