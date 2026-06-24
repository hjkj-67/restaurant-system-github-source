$destDir = Join-Path $PSScriptRoot "..\frontend\public\dishes"
New-Item -ItemType Directory -Force -Path $destDir | Out-Null

$images = @{
    "1.jpg"  = "https://images.unsplash.com/photo-1770911066463-c822907a9671?auto=format&fit=crop&w=800&q=80"
    "2.jpg"  = "https://upload.wikimedia.org/wikipedia/commons/thumb/3/38/Sliced_Peking_Duck_with_traditional_condiments.jpg/960px-Sliced_Peking_Duck_with_traditional_condiments.jpg"
    "3.jpg"  = "https://images.pexels.com/photos/3915855/pexels-photo-3915855.jpeg?auto=compress&cs=tinysrgb&w=800"
    "4.jpg"  = "https://images.unsplash.com/photo-1544025162-d76694265947?auto=format&fit=crop&w=800&q=80"
    "5.jpg"  = "https://images.pexels.com/photos/1267320/pexels-photo-1267320.jpeg?auto=compress&cs=tinysrgb&w=800"
    "6.jpg"  = "https://upload.wikimedia.org/wikipedia/commons/thumb/e/eb/HK_Lei_Yue_Mun_Village_%E9%AF%89%E9%AD%9A%E9%96%80%E6%9D%91_Chinese_Restaurant_food_green_vegetable_Nov-2013.jpg/1280px-HK_Lei_Yue_Mun_Village_%E9%AF%89%E9%AD%9A%E9%96%80%E6%9D%91_Chinese_Restaurant_food_green_vegetable_Nov-2013.jpg"
    "7.jpg"  = "https://images.unsplash.com/photo-1516684732162-798a0062be99?auto=format&fit=crop&w=800&q=80"
    "8.jpg"  = "https://upload.wikimedia.org/wikipedia/commons/thumb/6/69/Dim_sum_at_Yu_Garden_restaurant%2C_Hamburg.jpg/1280px-Dim_sum_at_Yu_Garden_restaurant%2C_Hamburg.jpg"
    "9.jpg"  = "https://images.pexels.com/photos/3535383/pexels-photo-3535383.jpeg?auto=compress&cs=tinysrgb&w=800"
    "10.jpg" = "https://images.unsplash.com/photo-1558030006-450675393462?auto=format&fit=crop&w=800&q=80"
    "11.jpg" = "https://images.pexels.com/photos/3616956/pexels-photo-3616956.jpeg?auto=compress&cs=tinysrgb&w=800"
    "12.jpg" = "https://images.pexels.com/photos/60616/fried-chicken-chicken-fried-crunchy-60616.jpeg?auto=compress&cs=tinysrgb&w=800"
    "13.jpg" = "https://images.pexels.com/photos/2313682/pexels-photo-2313682.jpeg?auto=compress&cs=tinysrgb&w=800"
    "14.jpg" = "https://images.unsplash.com/photo-1473093295043-cdd812d0e601?auto=format&fit=crop&w=800&q=80"
    "15.jpg" = "https://images.unsplash.com/photo-1563379926898-05f4575a45d8?auto=format&fit=crop&w=800&q=80"
    "16.jpg" = "https://images.unsplash.com/photo-1547592166-23ac45744acd?auto=format&fit=crop&w=800&q=80"
    "17.jpg" = "https://images.unsplash.com/photo-1559847844-5315695dadae?auto=format&fit=crop&w=800&q=80"
    "18.jpg" = "https://images.unsplash.com/photo-1512621776951-a57141f2eefd?auto=format&fit=crop&w=800&q=80"
    "19.jpg" = "https://images.unsplash.com/photo-1571877227200-a0d98ea607e9?auto=format&fit=crop&w=800&q=80"
    "20.jpg" = "https://images.unsplash.com/photo-1563805042-7684c019e1cb?auto=format&fit=crop&w=800&q=80"
    "21.jpg" = "https://images.unsplash.com/photo-1510812431401-41d2bd2722f3?auto=format&fit=crop&w=800&q=80"
    "22.jpg" = "https://images.pexels.com/photos/602750/pexels-photo-602750.jpeg?auto=compress&cs=tinysrgb&w=800"
    "23.jpg" = "https://images.pexels.com/photos/1283219/pexels-photo-1283219.jpeg?auto=compress&cs=tinysrgb&w=800"
    "24.jpg" = "https://upload.wikimedia.org/wikipedia/commons/thumb/d/d9/Bottle_of_Vess_Sparkling_Seltzer_Water_-_DPLA_-_18f722737af1be7c17886f6dc42b5c34_%28page_1%29.jpg/960px-Bottle_of_Vess_Sparkling_Seltzer_Water_-_DPLA_-_18f722737af1be7c17886f6dc42b5c34_%28page_1%29.jpg"
    "25.jpg" = "https://upload.wikimedia.org/wikipedia/commons/thumb/2/25/Bottle_of_Vess_Sparkling_Seltzer_Water_-_DPLA_-_18f722737af1be7c17886f6dc42b5c34_%28page_2%29.jpg/960px-Bottle_of_Vess_Sparkling_Seltzer_Water_-_DPLA_-_18f722737af1be7c17886f6dc42b5c34_%28page_2%29.jpg"
    "default.jpg" = "https://images.unsplash.com/photo-1414235077428-338989a2e8c0?auto=format&fit=crop&w=800&q=80"
}

foreach ($entry in $images.GetEnumerator()) {
    $out = Join-Path $destDir $entry.Key
    try {
        curl.exe -L -s -o $out $entry.Value
        $size = (Get-Item $out -ErrorAction Stop).Length
        if ($size -lt 8000) { throw "file too small ($size bytes)" }
        Write-Host "OK $($entry.Key) ($size bytes)"
    } catch {
        Write-Warning "FAIL $($entry.Key): $_"
    }
}
