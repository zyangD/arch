"C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe" --headless=new --disable-gpu --no-first-run --remote-debugging-port=9333 --user-data-dir="D:/project/arch-center/.compile-tmp/edge-profile" --window-size=1920,1080 about:blank &
EDGE_PID=$!
for i in $(seq 1 30); do
  if curl -s --noproxy "*" http://127.0.0.1:9333/json/version > /dev/null 2>&1; then break; fi
  sleep 1
done
PYTHONIOENCODING=utf-8 C:/Users/zhuozhuo/.workbuddy/binaries/python/envs/default/Scripts/python.exe D:/project/arch-center/tmp_take_shots.py
RC=$?
kill $EDGE_PID 2>/dev/null
exit $RC
