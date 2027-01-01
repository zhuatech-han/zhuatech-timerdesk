import Guest from "./Guest.vue";
import { createApp } from "vue";
import App from "./App.vue";
import "./style.css";
createApp(location.hash.startsWith("#order=") ? Guest : App).mount("#admin");
