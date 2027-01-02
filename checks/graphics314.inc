        fast=attempt==1
        tag='Rápido' if fast else 'Estável'
        rate='75' if fast else '100'
        scale='50' if fast else '100'
        if fast:tap(tag)
        tap('Jogar solo')
        waitfor('Clock active EE='+rate,55)
        time.sleep(30)
        state=logs()
        assert 'Started EE='+rate+' output=480x360 vk=false direct=true safeGL=true scale='+scale in state
        assert 'Fatal signal' not in state
        samples=re.findall(r'Sample ms=(\d+) ticks=(\d+) swaps=(\d+) omitted=(\d+) ee='+rate,state)
        assert len(samples)>=6
        ms,count,swaps,drop=map(sum,zip(*[tuple(map(int,s)) for s in samples[-6:]]))
        print('STATION_314_LOAD',tag,'ms',ms,'ticks',count,'swaps',swaps,'omitted',drop,
              'hz',round(count*1000/ms,2),'swaps/s',round(swaps*1000/ms,2),flush=True)
        assert ms>15000 and swaps>=3 and count>=3 and (fast or drop==0)
        raw=adb('shell','dumpsys','activity','activities')
        assert 'Ps2Player' in raw
        # Center of the GL layer, outside the launcher controls and counter.
        rgb=subprocess.check_output(['adb','exec-out','screencap'])
        import struct
        w,h,fmt=struct.unpack('<III',rgb[:12])
        assert (w,h)==(1600,720) and fmt in (1,2)
        data=rgb[-w*h*4:]
        mid=(w*(h//2)+w//2)*4
        pixel=list(data[mid:mid+3])
        print("STATION_314_LOAD_RGB",tag,pixel,flush=True)
        assert max(pixel)>55 and max(pixel)-min(pixel)>8
        sh('input','keyevent','KEYCODE_BACK')
        waitfor('Session closed',25)
        sh('am','force-stop',base)
        time.sleep(2)
except Exception:
    print('FAILURE DETAIL',logs()[-2300:])
    raise
