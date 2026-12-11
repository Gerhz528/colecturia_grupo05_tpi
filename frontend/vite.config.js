import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'
import tailwindcss from '@tailwindcss/vite'
import { VitePWA } from 'vite-plugin-pwa'

export default defineConfig({

    server: {
        host: '10.77.5.14',
        port: 5173,
        strictPort: true,
        hmr: false
    },

    preview: {
        host: '10.77.5.14',
        port: 5173,
        strictPort: true
    },

    plugins: [
        react(),
        tailwindcss(),
        VitePWA({
            disable: true
        })
    ]
})
